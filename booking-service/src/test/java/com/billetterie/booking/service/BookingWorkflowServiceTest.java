package com.billetterie.booking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.billetterie.booking.api.CurrentUser;
import com.billetterie.booking.api.dto.CreateReservationRequest;
import com.billetterie.booking.integration.grpc.PlaceInventoryClient;
import com.billetterie.booking.integration.soap.PartnerBookingResult;
import com.billetterie.booking.integration.soap.PartnerSoapClient;
import com.billetterie.booking.model.PartnerTrip;
import com.billetterie.booking.model.Reservation;
import com.billetterie.booking.model.ReservationStatus;
import com.billetterie.booking.model.Ticket;
import com.billetterie.booking.model.TravelerProfile;
import com.billetterie.place.grpc.GetAvailabilityResponse;
import com.billetterie.place.grpc.HoldPlacesResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class BookingWorkflowServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");
    private static final UUID USER_ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    @Mock
    private BookingStore bookingStore;

    @Mock
    private TripSearchService tripSearchService;

    @Mock
    private PlaceInventoryClient placeInventoryClient;

    @Mock
    private PartnerSoapClient partnerSoapClient;

    private BookingWorkflowService service;

    @BeforeEach
    void setUp() {
        service = new BookingWorkflowService(
                bookingStore,
                tripSearchService,
                placeInventoryClient,
                partnerSoapClient,
                Clock.fixed(NOW, ZoneOffset.UTC),
                6);
    }

    @Test
    void creationHoldsPlacesAndPersistsTheCalculatedAmount() {
        CurrentUser user = currentUser();
        PartnerTrip trip = trip();
        TravelerProfile traveler = traveler();
        CreateReservationRequest request = new CreateReservationRequest();
        request.setTrajetId(trip.getId());
        request.setNbPlaces(2);
        when(tripSearchService.requireCachedTrip(trip.getId())).thenReturn(trip);
        when(placeInventoryClient.ensureInventory(trip.getId(), 8))
                .thenReturn(GetAvailabilityResponse.newBuilder().setExists(true).build());
        when(placeInventoryClient.holdPlaces(any(), any(), any(Integer.class)))
                .thenReturn(HoldPlacesResponse.newBuilder()
                        .setSuccess(true)
                        .setHoldId(UUID.randomUUID().toString())
                        .setExpiresAtMs(NOW.plusSeconds(600).toEpochMilli())
                        .build());
        when(bookingStore.findOrCreateTraveler(user)).thenReturn(traveler);
        when(bookingStore.saveReservation(any(Reservation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.createReservation(user, request);

        assertEquals(ReservationStatus.EN_ATTENTE.name(), response.statut());
        assertEquals(new BigDecimal("91.00"), response.montant());
        verify(placeInventoryClient).holdPlaces(trip.getId(), response.id().toString(), 2);
    }

    @Test
    void aDatabaseFailureAfterHoldingPlacesTriggersCompensation() {
        CurrentUser user = currentUser();
        PartnerTrip trip = trip();
        CreateReservationRequest request = new CreateReservationRequest();
        request.setTrajetId(trip.getId());
        request.setNbPlaces(1);
        when(tripSearchService.requireCachedTrip(trip.getId())).thenReturn(trip);
        when(placeInventoryClient.ensureInventory(trip.getId(), 8))
                .thenReturn(GetAvailabilityResponse.newBuilder().setExists(true).build());
        when(placeInventoryClient.holdPlaces(any(), any(), any(Integer.class)))
                .thenReturn(HoldPlacesResponse.newBuilder()
                        .setSuccess(true)
                        .setExpiresAtMs(NOW.plusSeconds(600).toEpochMilli())
                        .build());
        when(bookingStore.findOrCreateTraveler(user)).thenReturn(traveler());
        when(bookingStore.saveReservation(any(Reservation.class)))
                .thenThrow(new DataIntegrityViolationException("database failure"));

        assertThrows(DataIntegrityViolationException.class, () -> service.createReservation(user, request));

        verify(placeInventoryClient).releasePlaces(any());
    }

    @Test
    void confirmationCallsPartnerAndPlaceServicesBeforeIssuingTheTicket() {
        CurrentUser user = currentUser();
        Reservation reservation = new Reservation(
                USER_ID,
                "trip-1",
                1,
                new BigDecimal("45.50"),
                NOW.plusSeconds(600),
                NOW);
        TravelerProfile traveler = traveler();
        Ticket ticket = new Ticket(reservation.getId(), "BIL-TEST", "base64", NOW);
        BookingStore.ConfirmedBooking confirmed = new BookingStore.ConfirmedBooking(reservation, ticket);
        when(bookingStore.findOwnedReservation(reservation.getId(), USER_ID)).thenReturn(Optional.of(reservation));
        when(bookingStore.findTraveler(USER_ID)).thenReturn(Optional.of(traveler));
        when(partnerSoapClient.confirmBooking(
                reservation.getTripId(), reservation.getId().toString(), 1, traveler))
                .thenReturn(new PartnerBookingResult("PARTNER-1", "CONFIRMEE", "confirmed"));
        when(bookingStore.confirmAndIssueTicket(
                reservation.getId(), USER_ID, "PARTNER-1", null, null)).thenReturn(confirmed);

        var response = service.confirmReservation(reservation.getId(), user, null);

        assertEquals(reservation.getId(), response.id());
        verify(placeInventoryClient).confirmHold(reservation.getId().toString());
    }

    private CurrentUser currentUser() {
        return new CurrentUser(USER_ID, "traveler@example.test", "Voyageur", "Test", null);
    }

    private TravelerProfile traveler() {
        return new TravelerProfile(USER_ID, "Voyageur", "Test", "traveler@example.test", null, NOW);
    }

    private PartnerTrip trip() {
        return new PartnerTrip(
                "trip-1",
                "partner-1",
                "Tunis",
                "Sfax",
                OffsetDateTime.ofInstant(NOW.plusSeconds(3600), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(NOW.plusSeconds(7200), ZoneOffset.UTC),
                new BigDecimal("45.50"),
                8);
    }
}
