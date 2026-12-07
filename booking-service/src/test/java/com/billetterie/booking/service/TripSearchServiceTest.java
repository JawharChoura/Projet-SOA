package com.billetterie.booking.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.billetterie.booking.integration.grpc.PlaceInventoryClient;
import com.billetterie.booking.integration.soap.PartnerSoapClient;
import com.billetterie.booking.integration.soap.PartnerTripData;
import com.billetterie.booking.api.BookingException;
import com.billetterie.booking.model.PartnerTrip;
import com.billetterie.place.grpc.GetAvailabilityResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TripSearchServiceTest {

    @Mock
    private PartnerSoapClient partnerSoapClient;

    @Mock
    private PlaceInventoryClient placeInventoryClient;

    @Mock
    private BookingStore bookingStore;

    @InjectMocks
    private TripSearchService tripSearchService;

    @Test
    void searchCachesPartnerTripsAndInitializesInventoryOnlyWhenMissing() {
        LocalDate date = LocalDate.parse("2026-11-25");
        PartnerTripData trip = new PartnerTripData(
                "trip-1",
                "partner-1",
                "Tunis",
                "Sfax",
                OffsetDateTime.of(2026, 11, 25, 8, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2026, 11, 25, 11, 0, 0, 0, ZoneOffset.UTC),
                new BigDecimal("45.50"),
                12,
                "BUS");
        when(partnerSoapClient.searchTrips("Tunis", "Sfax", date)).thenReturn(List.of(trip));
        when(placeInventoryClient.getAvailability("trip-1"))
                .thenReturn(GetAvailabilityResponse.newBuilder().setExists(false).build());
        when(placeInventoryClient.ensureInventory("trip-1", 12))
                .thenReturn(GetAvailabilityResponse.newBuilder()
                        .setExists(true)
                        .setPlacesDisponibles(10)
                        .build());

        var result = tripSearchService.search("Tunis", "Sfax", date);

        assertEquals(1, result.size());
        assertEquals(10, result.get(0).placesDisponibles());
        assertEquals("BUS", result.get(0).vehicleType());
        verify(bookingStore).cacheTrips(List.of(trip));
        verify(placeInventoryClient).ensureInventory("trip-1", 12);
    }

    @Test
    void zeroCapacityPartnerTripsAreReturnedWithoutCreatingAnInvalidInventory() {
        LocalDate date = LocalDate.parse("2026-11-25");
        PartnerTripData trip = new PartnerTripData(
                "trip-1",
                "partner-1",
                "Tunis",
                "Sfax",
                OffsetDateTime.of(2026, 11, 25, 8, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2026, 11, 25, 11, 0, 0, 0, ZoneOffset.UTC),
                new BigDecimal("45.50"),
                0,
                "BUS");
        when(partnerSoapClient.searchTrips("Tunis", "Sfax", date)).thenReturn(List.of(trip));
        when(placeInventoryClient.getAvailability("trip-1"))
                .thenReturn(GetAvailabilityResponse.newBuilder().setExists(false).build());

        var result = tripSearchService.search("Tunis", "Sfax", date);

        assertEquals(0, result.get(0).placesDisponibles());
    }

    @Test
    void reservationRejectsAStaleTripThatThePartnerHasRetired() {
        PartnerTrip cached = new PartnerTrip(
                "trip-1",
                "partner-1",
                "Tunis",
                "Sfax",
                OffsetDateTime.of(2026, 11, 25, 8, 0, 0, 0, ZoneOffset.UTC),
                OffsetDateTime.of(2026, 11, 25, 11, 0, 0, 0, ZoneOffset.UTC),
                new BigDecimal("45.50"),
                12);
        when(bookingStore.findTrip("trip-1")).thenReturn(Optional.of(cached));
        when(partnerSoapClient.searchTrips("Tunis", "Sfax", LocalDate.parse("2026-11-25")))
                .thenReturn(List.of());

        assertThatThrownBy(() -> tripSearchService.requireCachedTrip("trip-1"))
                .isInstanceOf(BookingException.class)
                .hasMessage("Ce voyage n’est plus disponible");
    }
}
