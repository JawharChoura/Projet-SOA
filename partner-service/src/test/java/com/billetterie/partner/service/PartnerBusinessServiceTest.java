package com.billetterie.partner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.billetterie.partner.model.PartnerBooking;
import com.billetterie.partner.model.PartnerTrip;
import com.billetterie.partner.model.VehicleType;
import com.billetterie.partner.repository.PartnerBookingRepository;
import com.billetterie.partner.repository.PartnerTripRepository;
import com.billetterie.partner.soap.AlreadyCancelledSoapException;
import com.billetterie.partner.soap.TripFullSoapException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class PartnerBusinessServiceTest {

    private static final String TRIP_ID = "TUN-SFX-20261125-0800";
    private static final String RESERVATION_ID = "b9c9b8a4-c539-4c06-99bd-9938480d5d9b";
    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");

    @Mock
    private PartnerTripRepository trips;
    @Mock
    private PartnerBookingRepository bookings;

    private PartnerBusinessService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new PartnerBusinessService(
                trips,
                bookings,
                Clock.fixed(NOW, ZoneOffset.UTC),
                0);
    }

    @Test
    void confirmBookingReservesPartnerInventoryAndReturnsPersistentReference() {
        PartnerTrip trip = tripWithCapacity(3);
        when(bookings.findByReservationId(RESERVATION_ID)).thenReturn(Optional.empty());
        when(trips.findForUpdateById(TRIP_ID)).thenReturn(Optional.of(trip));
        when(bookings.save(any(PartnerBooking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PartnerBooking result = service.confirmBooking(
                TRIP_ID,
                RESERVATION_ID,
                2,
                "Ben Ali",
                "Ahmed",
                "ahmed@example.com",
                null);

        assertThat(result.getPartnerReference()).startsWith("PART-");
        assertThat(result.getReservationId()).isEqualTo(RESERVATION_ID);
        assertThat(trip.getAvailablePlaces()).isEqualTo(1);
        verify(bookings).save(any(PartnerBooking.class));
    }

    @Test
    void repeatedConfirmationIsIdempotentForSameReservation() {
        PartnerTrip trip = tripWithCapacity(3);
        PartnerBooking existing = booking();
        when(bookings.findByReservationId(RESERVATION_ID)).thenReturn(Optional.of(existing));

        PartnerBooking result = service.confirmBooking(
                TRIP_ID,
                RESERVATION_ID,
                2,
                "Ben Ali",
                "Ahmed",
                "ahmed@example.com",
                null);

        assertThat(result).isSameAs(existing);
        assertThat(trip.getAvailablePlaces()).isEqualTo(3);
        verify(trips, never()).findForUpdateById(TRIP_ID);
        verify(bookings, never()).save(any(PartnerBooking.class));
    }

    @Test
    void confirmationRejectsInsufficientPartnerInventory() {
        when(bookings.findByReservationId(RESERVATION_ID)).thenReturn(Optional.empty());
        when(trips.findForUpdateById(TRIP_ID)).thenReturn(Optional.of(tripWithCapacity(1)));

        assertThatThrownBy(() -> service.confirmBooking(
                TRIP_ID,
                RESERVATION_ID,
                2,
                "Ben Ali",
                "Ahmed",
                "ahmed@example.com",
                null))
                .isInstanceOf(TripFullSoapException.class);
    }

    @Test
    void cancelBookingRestoresPlacesAndRejectsSecondCancellation() {
        PartnerTrip trip = tripWithCapacity(3);
        trip.reserve(2);
        PartnerBooking booking = booking();
        when(bookings.findForUpdateByPartnerReference(booking.getPartnerReference()))
                .thenReturn(Optional.of(booking));
        when(trips.findForUpdateById(TRIP_ID)).thenReturn(Optional.of(trip));

        service.cancelBooking(booking.getPartnerReference());

        assertThat(trip.getAvailablePlaces()).isEqualTo(3);
        assertThat(booking.getStatus().name()).isEqualTo("ANNULEE");
        assertThatThrownBy(() -> service.cancelBooking(booking.getPartnerReference()))
                .isInstanceOf(AlreadyCancelledSoapException.class);
    }

    private PartnerTrip tripWithCapacity(int capacity) {
        return new PartnerTrip(
                TRIP_ID,
                "PARTNER-001",
                "Tunis",
                "Sfax",
                OffsetDateTime.parse("2026-11-25T08:00:00Z"),
                OffsetDateTime.parse("2026-11-25T11:30:00Z"),
                new BigDecimal("45.50"),
                capacity,
                VehicleType.BUS);
    }

    private PartnerBooking booking() {
        return new PartnerBooking(
                "PART-EXISTING",
                RESERVATION_ID,
                TRIP_ID,
                2,
                "Ben Ali",
                "Ahmed",
                "ahmed@example.com",
                null,
                NOW);
    }
}
