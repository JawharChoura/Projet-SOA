package com.billetterie.place.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.billetterie.place.model.HoldStatus;
import com.billetterie.place.model.PlaceHold;
import com.billetterie.place.model.TripPlaces;
import com.billetterie.place.repository.PlaceHoldRepository;
import com.billetterie.place.repository.TripPlacesRepository;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlaceInventoryServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");

    @Mock
    private TripPlacesRepository tripPlacesRepository;

    @Mock
    private PlaceHoldRepository placeHoldRepository;

    private PlaceInventoryService service;

    @BeforeEach
    void setUp() {
        service = new PlaceInventoryService(
                tripPlacesRepository,
                placeHoldRepository,
                Clock.fixed(NOW, ZoneOffset.UTC),
                10);
    }

    @Test
    void unknownTripReturnsAnExplicitNonexistentSnapshot() {
        when(tripPlacesRepository.findById("trip-1")).thenReturn(Optional.empty());

        PlaceInventoryService.AvailabilitySnapshot snapshot = service.getAvailability("trip-1");

        assertFalse(snapshot.exists());
        assertEquals("trip-1", snapshot.tripId());
    }

    @Test
    void holdAtomicallyReducesAvailablePlacesAndCreatesAnExpiringHold() {
        TripPlaces trip = new TripPlaces("trip-1", 5);
        when(tripPlacesRepository.findByTripIdForUpdate("trip-1")).thenReturn(Optional.of(trip));
        when(placeHoldRepository.findByReservationIdForUpdate("reservation-1")).thenReturn(Optional.empty());
        when(placeHoldRepository.saveAndFlush(any(PlaceHold.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(tripPlacesRepository.saveAndFlush(any(TripPlaces.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PlaceInventoryService.HoldResult result = service.holdPlaces("trip-1", "reservation-1", 2);

        assertEquals(3, trip.getAvailablePlaces());
        assertEquals("trip-1", result.tripId());
        assertTrue(result.changed());
        assertEquals(NOW.plusSeconds(600).toEpochMilli(), result.expiresAtMillis());
    }

    @Test
    void repeatingTheSameActiveHoldIsIdempotent() {
        TripPlaces trip = new TripPlaces("trip-1", 5);
        trip.hold(2);
        PlaceHold hold = new PlaceHold("reservation-1", "trip-1", 2, NOW.plusSeconds(600));
        when(tripPlacesRepository.findByTripIdForUpdate("trip-1")).thenReturn(Optional.of(trip));
        when(placeHoldRepository.findByReservationIdForUpdate("reservation-1")).thenReturn(Optional.of(hold));

        PlaceInventoryService.HoldResult result = service.holdPlaces("trip-1", "reservation-1", 2);

        assertFalse(result.changed());
        assertEquals(3, result.availablePlaces());
        assertEquals(3, trip.getAvailablePlaces());
    }

    @Test
    void holdRejectsRequestsThatExceedAvailableInventory() {
        TripPlaces trip = new TripPlaces("trip-1", 2);
        when(tripPlacesRepository.findByTripIdForUpdate("trip-1")).thenReturn(Optional.of(trip));
        when(placeHoldRepository.findByReservationIdForUpdate("reservation-1")).thenReturn(Optional.empty());

        StatusRuntimeException exception = assertThrows(StatusRuntimeException.class,
                () -> service.holdPlaces("trip-1", "reservation-1", 3));

        assertEquals(Status.Code.RESOURCE_EXHAUSTED, exception.getStatus().getCode());
        assertEquals(2, trip.getAvailablePlaces());
    }

    @Test
    void confirmingAnExpiredHoldReleasesItsPlacesAndReturnsFailedPrecondition() {
        TripPlaces trip = new TripPlaces("trip-1", 2);
        trip.hold(2);
        PlaceHold hold = new PlaceHold("reservation-1", "trip-1", 2, NOW.minusSeconds(1));
        when(placeHoldRepository.findByReservationId("reservation-1")).thenReturn(Optional.of(hold));
        when(tripPlacesRepository.findByTripIdForUpdate("trip-1")).thenReturn(Optional.of(trip));
        when(placeHoldRepository.findByReservationIdForUpdate("reservation-1")).thenReturn(Optional.of(hold));
        when(tripPlacesRepository.saveAndFlush(any(TripPlaces.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PlaceInventoryService.OperationResult result = service.confirmHold("reservation-1");

        assertFalse(result.success());
        assertEquals(Status.Code.FAILED_PRECONDITION, result.errorCode());
        assertEquals(2, trip.getAvailablePlaces());
        assertEquals(HoldStatus.EXPIRED, hold.getStatus());
    }
}
