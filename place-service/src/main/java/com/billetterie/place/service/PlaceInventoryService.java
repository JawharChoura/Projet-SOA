package com.billetterie.place.service;

import com.billetterie.place.model.HoldStatus;
import com.billetterie.place.model.PlaceHold;
import com.billetterie.place.model.TripPlaces;
import com.billetterie.place.repository.ExpiredHoldProjection;
import com.billetterie.place.repository.PlaceHoldRepository;
import com.billetterie.place.repository.TripPlacesRepository;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlaceInventoryService {

    private final TripPlacesRepository tripPlacesRepository;
    private final PlaceHoldRepository placeHoldRepository;
    private final Clock clock;
    private final long holdDurationMinutes;

    public PlaceInventoryService(
            TripPlacesRepository tripPlacesRepository,
            PlaceHoldRepository placeHoldRepository,
            Clock clock,
            @Value("${place.hold.duration-minutes:10}") long holdDurationMinutes) {
        this.tripPlacesRepository = tripPlacesRepository;
        this.placeHoldRepository = placeHoldRepository;
        this.clock = clock;
        this.holdDurationMinutes = holdDurationMinutes;
    }

    @Transactional(readOnly = true)
    public AvailabilitySnapshot getAvailability(String tripId) {
        validateIdentifier(tripId, "trajet_id", 100);
        return tripPlacesRepository.findById(tripId)
                .map(this::snapshot)
                .orElseGet(() -> new AvailabilitySnapshot(tripId, 0, 0, 0, false));
    }

    @Transactional
    public AvailabilitySnapshot initializeTrip(String tripId, int capacity) {
        validateIdentifier(tripId, "trajet_id", 100);
        if (capacity <= 0) {
            throw status(Status.INVALID_ARGUMENT, "capacite_totale doit être supérieure à zéro");
        }

        try {
            TripPlaces trip = tripPlacesRepository.saveAndFlush(new TripPlaces(tripId, capacity));
            return snapshot(trip);
        } catch (DataIntegrityViolationException exception) {
            throw status(Status.ALREADY_EXISTS, "Le stock de ce trajet existe déjà");
        }
    }

    @Transactional
    public HoldResult holdPlaces(String tripId, String reservationId, int numberOfPlaces) {
        validateIdentifier(tripId, "trajet_id", 100);
        validateIdentifier(reservationId, "reservation_id", 128);
        if (numberOfPlaces <= 0) {
            throw status(Status.INVALID_ARGUMENT, "nb_places doit être supérieure à zéro");
        }

        TripPlaces trip = requireTripForUpdate(tripId);
        Instant now = clock.instant();
        Optional<PlaceHold> existing = placeHoldRepository.findByReservationIdForUpdate(reservationId);
        if (existing.isPresent()) {
            PlaceHold hold = existing.get();
            if (!hold.getTripId().equals(tripId) || hold.getNumberOfPlaces() != numberOfPlaces) {
                throw status(Status.ALREADY_EXISTS, "reservation_id est déjà associé à une autre retenue");
            }
            if (hold.getStatus() == HoldStatus.ACTIVE && now.isBefore(hold.getExpiresAt())) {
                return holdResult(hold, trip, false, "Retenue déjà créée");
            }
            throw status(Status.FAILED_PRECONDITION, "La retenue n'est plus active");
        }

        if (trip.getAvailablePlaces() < numberOfPlaces) {
            throw status(Status.RESOURCE_EXHAUSTED, "Stock de places insuffisant");
        }

        Instant expiresAt = now.plusSeconds(holdDurationMinutes * 60);
        PlaceHold hold = new PlaceHold(reservationId, tripId, numberOfPlaces, expiresAt);
        try {
            placeHoldRepository.saveAndFlush(hold);
        } catch (DataIntegrityViolationException exception) {
            throw status(Status.ALREADY_EXISTS, "reservation_id est déjà utilisé");
        }

        trip.hold(numberOfPlaces);
        tripPlacesRepository.saveAndFlush(trip);
        return holdResult(hold, trip, true, "Places retenues");
    }

    @Transactional
    public OperationResult confirmHold(String reservationId) {
        validateIdentifier(reservationId, "reservation_id", 128);
        PlaceHold observed = placeHoldRepository.findByReservationId(reservationId)
                .orElseThrow(() -> status(Status.NOT_FOUND, "Réservation introuvable"));
        TripPlaces trip = requireTripForUpdate(observed.getTripId());
        PlaceHold hold = placeHoldRepository.findByReservationIdForUpdate(reservationId)
                .orElseThrow(() -> status(Status.NOT_FOUND, "Réservation introuvable"));

        if (hold.getStatus() == HoldStatus.CONFIRMED) {
            return operationResult(true, "Retenue déjà confirmée", trip, false, null, "CONFIRM");
        }
        if (hold.getStatus() != HoldStatus.ACTIVE) {
            return operationResult(false, "La retenue n'est plus active", trip, false,
                    Status.FAILED_PRECONDITION.getCode(), "CONFIRM");
        }
        if (!clock.instant().isBefore(hold.getExpiresAt())) {
            trip.release(hold.getNumberOfPlaces());
            hold.expire();
            tripPlacesRepository.saveAndFlush(trip);
            return operationResult(false, "La retenue a expiré", trip, true,
                    Status.FAILED_PRECONDITION.getCode(), "RELEASE");
        }

        hold.confirm();
        placeHoldRepository.saveAndFlush(hold);
        return operationResult(true, "Retenue confirmée", trip, true, null, "CONFIRM");
    }

    @Transactional
    public OperationResult releasePlaces(String reservationId) {
        validateIdentifier(reservationId, "reservation_id", 128);
        PlaceHold observed = placeHoldRepository.findByReservationId(reservationId)
                .orElseThrow(() -> status(Status.NOT_FOUND, "Réservation introuvable"));
        TripPlaces trip = requireTripForUpdate(observed.getTripId());
        PlaceHold hold = placeHoldRepository.findByReservationIdForUpdate(reservationId)
                .orElseThrow(() -> status(Status.NOT_FOUND, "Réservation introuvable"));

        if (hold.getStatus() == HoldStatus.RELEASED || hold.getStatus() == HoldStatus.EXPIRED) {
            return operationResult(true, "Places déjà libérées", trip, false, null, "RELEASE");
        }

        boolean expired = hold.getStatus() == HoldStatus.ACTIVE
                && !clock.instant().isBefore(hold.getExpiresAt());
        trip.release(hold.getNumberOfPlaces());
        if (expired) {
            hold.expire();
        } else {
            hold.release();
        }
        tripPlacesRepository.saveAndFlush(trip);
        return operationResult(true, expired ? "Retenue expirée et places libérées" : "Places libérées",
                trip, true, null, "RELEASE");
    }

    @Transactional
    public List<AvailabilityChange> expireHolds() {
        Instant now = clock.instant();
        List<ExpiredHoldProjection> expired = placeHoldRepository
                .findAllByStatusAndExpiresAtLessThanEqual(HoldStatus.ACTIVE, now);
        List<AvailabilityChange> changes = new ArrayList<>();

        for (ExpiredHoldProjection candidate : expired) {
            TripPlaces trip = tripPlacesRepository.findByTripIdForUpdate(candidate.getTripId()).orElse(null);
            if (trip == null) {
                continue;
            }
            PlaceHold hold = placeHoldRepository.findByReservationIdForUpdate(candidate.getReservationId())
                    .orElse(null);
            if (hold == null || hold.getStatus() != HoldStatus.ACTIVE || hold.getExpiresAt().isAfter(now)) {
                continue;
            }

            trip.release(hold.getNumberOfPlaces());
            hold.expire();
            tripPlacesRepository.saveAndFlush(trip);
            changes.add(new AvailabilityChange(trip.getTripId(), trip.getAvailablePlaces(),
                    trip.getVersion(), "RELEASE"));
        }
        return changes;
    }

    private TripPlaces requireTripForUpdate(String tripId) {
        return tripPlacesRepository.findByTripIdForUpdate(tripId)
                .orElseThrow(() -> status(Status.NOT_FOUND, "Trajet introuvable"));
    }

    private AvailabilitySnapshot snapshot(TripPlaces trip) {
        return new AvailabilitySnapshot(trip.getTripId(), trip.getTotalCapacity(),
                trip.getAvailablePlaces(), trip.getVersion(), true);
    }

    private HoldResult holdResult(PlaceHold hold, TripPlaces trip, boolean changed, String message) {
        return new HoldResult(message, trip.getTripId(), trip.getAvailablePlaces(), hold.getHoldId().toString(),
                hold.getExpiresAt().toEpochMilli(), trip.getVersion(), changed);
    }

    private OperationResult operationResult(
            boolean success,
            String message,
            TripPlaces trip,
            boolean changed,
            Status.Code errorCode,
            String eventType) {
        return new OperationResult(success, message, trip.getTripId(), trip.getAvailablePlaces(),
                trip.getVersion(), errorCode, changed, eventType);
    }

    private void validateIdentifier(String value, String field, int maxLength) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw status(Status.INVALID_ARGUMENT, field + " est obligatoire et sa longueur doit être <= " + maxLength);
        }
    }

    private StatusRuntimeException status(Status status, String description) {
        return status.withDescription(description).asRuntimeException();
    }

    public record AvailabilitySnapshot(
            String tripId,
            int totalCapacity,
            int availablePlaces,
            long version,
            boolean exists) {
    }

    public record HoldResult(
            String message,
            String tripId,
            int availablePlaces,
            String holdId,
            long expiresAtMillis,
            long version,
            boolean changed) {
    }

    public record OperationResult(
            boolean success,
            String message,
            String tripId,
            int availablePlaces,
            long version,
            Status.Code errorCode,
            boolean changed,
            String eventType) {
    }

    public record AvailabilityChange(String tripId, int availablePlaces, long version, String eventType) {
    }
}
