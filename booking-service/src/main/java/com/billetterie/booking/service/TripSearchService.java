package com.billetterie.booking.service;

import com.billetterie.booking.api.BookingException;
import com.billetterie.booking.api.dto.AvailabilityResponse;
import com.billetterie.booking.api.dto.TripResponse;
import com.billetterie.booking.integration.grpc.PlaceInventoryClient;
import com.billetterie.booking.integration.soap.PartnerSoapClient;
import com.billetterie.booking.integration.soap.PartnerTripData;
import com.billetterie.booking.model.PartnerTrip;
import com.billetterie.place.grpc.GetAvailabilityResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class TripSearchService {

    private final PartnerSoapClient partnerSoapClient;
    private final PlaceInventoryClient placeInventoryClient;
    private final BookingStore bookingStore;

    public TripSearchService(
            PartnerSoapClient partnerSoapClient,
            PlaceInventoryClient placeInventoryClient,
            BookingStore bookingStore) {
        this.partnerSoapClient = partnerSoapClient;
        this.placeInventoryClient = placeInventoryClient;
        this.bookingStore = bookingStore;
    }

    public List<TripResponse> search(String origin, String destination, LocalDate date) {
        if (origin == null || origin.isBlank() || destination == null || destination.isBlank() || date == null) {
            throw new BookingException(HttpStatus.BAD_REQUEST, "origine, destination et date sont obligatoires");
        }

        List<PartnerTripData> partnerTrips = partnerSoapClient.searchTrips(origin, destination, date);
        bookingStore.cacheTrips(partnerTrips);

        return partnerTrips.stream()
                .map(trip -> toResponse(trip, resolveAvailability(trip)))
                .toList();
    }

    public AvailabilityResponse getAvailability(String tripId) {
        GetAvailabilityResponse availability = placeInventoryClient.getAvailability(tripId);
        if (!availability.getExists()) {
            throw new BookingException(HttpStatus.NOT_FOUND, "Trajet introuvable");
        }
        return new AvailabilityResponse(tripId, availability.getPlacesDisponibles());
    }

    public PartnerTrip requireCachedTrip(String tripId) {
        PartnerTrip cached = bookingStore.findTrip(tripId)
                .orElseThrow(() -> new BookingException(
                        HttpStatus.NOT_FOUND, "Trajet introuvable; recherchez d'abord le trajet"));
        List<PartnerTripData> currentTrips = partnerSoapClient.searchTrips(
                cached.getOrigin(),
                cached.getDestination(),
                cached.getDepartureAt().toLocalDate());
        PartnerTripData currentTrip = currentTrips.stream()
                .filter(trip -> trip.id().equals(tripId))
                .findFirst()
                .orElseThrow(() -> new BookingException(HttpStatus.NOT_FOUND, "Ce voyage n’est plus disponible"));
        bookingStore.cacheTrips(List.of(currentTrip));
        return bookingStore.findTrip(tripId)
                .orElseThrow(() -> new BookingException(HttpStatus.NOT_FOUND, "Ce voyage n’est plus disponible"));
    }

    private int resolveAvailability(PartnerTripData trip) {
        GetAvailabilityResponse existing = placeInventoryClient.getAvailability(trip.id());
        if (existing.getExists()) {
            return existing.getPlacesDisponibles();
        }
        if (trip.availablePlaces() <= 0) {
            return 0;
        }
        return placeInventoryClient.ensureInventory(trip.id(), trip.availablePlaces())
                .getPlacesDisponibles();
    }

    private TripResponse toResponse(PartnerTripData trip, int availablePlaces) {
        return new TripResponse(
                trip.id(),
                trip.origin(),
                trip.destination(),
                trip.departureAt(),
                trip.arrivalAt(),
                trip.price(),
                availablePlaces,
                trip.vehicleType());
    }
}
