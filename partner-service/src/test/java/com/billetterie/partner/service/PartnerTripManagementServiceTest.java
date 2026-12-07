package com.billetterie.partner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.billetterie.partner.api.dto.CreateTripRequest;
import com.billetterie.partner.api.dto.UpdateTripRequest;
import com.billetterie.partner.model.PartnerTrip;
import com.billetterie.partner.model.VehicleType;
import com.billetterie.partner.repository.PartnerBookingRepository;
import com.billetterie.partner.repository.PartnerTripRepository;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class PartnerTripManagementServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Mock
    private PartnerTripRepository trips;
    @Mock
    private PartnerBookingRepository bookings;

    private PartnerTripManagementService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new PartnerTripManagementService(
                trips,
                bookings,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createTripUsesAuthenticatedPartnerCodeAndInitializesCapacity() {
        when(trips.saveAndFlush(any(PartnerTrip.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.createTrip("PARTNER-01", new CreateTripRequest(
                " Tunis ",
                "Sfax",
                OffsetDateTime.parse("2026-12-02T08:00:00Z"),
                OffsetDateTime.parse("2026-12-02T11:00:00Z"),
                new BigDecimal("45.50"),
                40,
                VehicleType.BUS));

        assertThat(result.partnerCode()).isEqualTo("PARTNER-01");
        assertThat(result.origin()).isEqualTo("Tunis");
        assertThat(result.capacity()).isEqualTo(40);
        assertThat(result.availablePlaces()).isEqualTo(40);
        assertThat(result.active()).isTrue();
        assertThat(result.vehicleType()).isEqualTo(VehicleType.BUS);
    }

    @Test
    void updateTripChangesVehicleType() {
        PartnerTrip trip = trip();
        when(trips.findById("trip-1")).thenReturn(Optional.of(trip));
        when(trips.saveAndFlush(any(PartnerTrip.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.updateTrip("trip-1", "PARTNER-01", false, new UpdateTripRequest(
                "Tunis",
                "Sfax",
                OffsetDateTime.parse("2026-12-03T08:00:00Z"),
                OffsetDateTime.parse("2026-12-03T11:00:00Z"),
                new BigDecimal("50.00"),
                VehicleType.TRAIN));

        assertThat(result.vehicleType()).isEqualTo(VehicleType.TRAIN);
        assertThat(trip.getVehicleType()).isEqualTo(VehicleType.TRAIN);
    }

    @Test
    void partnerCannotRetireAnotherPartnersTrip() {
        PartnerTrip trip = trip();
        when(trips.findById("trip-1")).thenReturn(Optional.of(trip));

        assertThatThrownBy(() -> service.retireTrip("trip-1", "PARTNER-02", false))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void retiringTripKeepsTheRecordAndMarksItInactive() {
        PartnerTrip trip = trip();
        when(trips.findById("trip-1")).thenReturn(Optional.of(trip));
        when(trips.saveAndFlush(any(PartnerTrip.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.retireTrip("trip-1", "PARTNER-01", false);

        assertThat(trip.isActive()).isFalse();
        verify(trips).saveAndFlush(trip);
    }

    private PartnerTrip trip() {
        return new PartnerTrip(
                "trip-1",
                "PARTNER-01",
                "Tunis",
                "Sfax",
                OffsetDateTime.parse("2026-12-02T08:00:00Z"),
                OffsetDateTime.parse("2026-12-02T11:00:00Z"),
                new BigDecimal("45.50"),
                40,
                VehicleType.BUS);
    }
}
