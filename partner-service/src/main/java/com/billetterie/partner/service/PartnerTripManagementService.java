package com.billetterie.partner.service;

import com.billetterie.partner.api.dto.CreateTripRequest;
import com.billetterie.partner.api.dto.PartnerBookingResponse;
import com.billetterie.partner.api.dto.PartnerTripResponse;
import com.billetterie.partner.api.dto.UpdateTripRequest;
import com.billetterie.partner.model.PartnerTrip;
import com.billetterie.partner.repository.PartnerBookingRepository;
import com.billetterie.partner.repository.PartnerTripRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PartnerTripManagementService {

    private final PartnerTripRepository trips;
    private final PartnerBookingRepository bookings;
    private final Clock clock;

    public PartnerTripManagementService(
            PartnerTripRepository trips,
            PartnerBookingRepository bookings,
            Clock clock) {
        this.trips = trips;
        this.bookings = bookings;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PartnerTripResponse> getTrips(String partnerCode, boolean admin) {
        List<PartnerTrip> result = admin
                ? trips.findAllByOrderByDepartureAtAsc()
                : trips.findAllByPartnerCodeOrderByDepartureAtAsc(partnerCode);
        return result.stream().map(PartnerTripResponse::from).toList();
    }

    @Transactional
    public PartnerTripResponse createTrip(String partnerCode, CreateTripRequest request) {
        validateTimes(request.departureAt(), request.arrivalAt());
        String origin = request.origin().trim();
        String destination = request.destination().trim();
        if (origin.equalsIgnoreCase(destination)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le départ et l’arrivée doivent être différents");
        }

        String id = "TRIP-" + UUID.randomUUID();
        PartnerTrip trip = new PartnerTrip(
                id,
                partnerCode,
                origin,
                destination,
                request.departureAt(),
                request.arrivalAt(),
                request.price(),
                request.capacity(),
                request.vehicleType());
        return PartnerTripResponse.from(trips.saveAndFlush(trip));
    }

    @Transactional
    public PartnerTripResponse updateTrip(
            String id,
            String partnerCode,
            boolean admin,
            UpdateTripRequest request) {
        validateTimes(request.departureAt(), request.arrivalAt());
        PartnerTrip trip = requireAccessibleTrip(id, partnerCode, admin, true);
        String origin = request.origin().trim();
        String destination = request.destination().trim();
        if (origin.equalsIgnoreCase(destination)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le départ et l’arrivée doivent être différents");
        }
        trip.updateDetails(
                origin,
                destination,
                request.departureAt(),
                request.arrivalAt(),
                request.price(),
                request.vehicleType());
        return PartnerTripResponse.from(trips.saveAndFlush(trip));
    }

    @Transactional
    public void retireTrip(String id, String partnerCode, boolean admin) {
        PartnerTrip trip = requireAccessibleTrip(id, partnerCode, admin, true);
        trip.retire();
        trips.saveAndFlush(trip);
    }

    @Transactional(readOnly = true)
    public List<PartnerBookingResponse> getBookings(String id, String partnerCode, boolean admin) {
        requireAccessibleTrip(id, partnerCode, admin, false);
        return bookings.findAllByTripIdInOrderByCreatedAtDesc(List.of(id)).stream()
                .map(PartnerBookingResponse::from)
                .toList();
    }

    private PartnerTrip requireAccessibleTrip(
            String id,
            String partnerCode,
            boolean admin,
            boolean requireActive) {
        PartnerTrip trip = trips.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Voyage introuvable"));
        if (!admin && !trip.getPartnerCode().equals(partnerCode)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Voyage introuvable");
        }
        if (requireActive && !trip.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce voyage a déjà été retiré");
        }
        return trip;
    }

    private void validateTimes(OffsetDateTime departureAt, OffsetDateTime arrivalAt) {
        if (!departureAt.isAfter(OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC))
                || !arrivalAt.isAfter(departureAt)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Le départ doit être futur et l’arrivée postérieure au départ");
        }
    }
}
