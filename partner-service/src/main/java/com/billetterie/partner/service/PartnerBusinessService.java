package com.billetterie.partner.service;

import com.billetterie.partner.model.PartnerBooking;
import com.billetterie.partner.model.PartnerBookingStatus;
import com.billetterie.partner.model.PartnerTrip;
import com.billetterie.partner.repository.PartnerBookingRepository;
import com.billetterie.partner.repository.PartnerTripRepository;
import com.billetterie.partner.soap.AlreadyCancelledSoapException;
import com.billetterie.partner.soap.BookingNotFoundSoapException;
import com.billetterie.partner.soap.InvalidDateSoapException;
import com.billetterie.partner.soap.InvalidPartnerRequestException;
import com.billetterie.partner.soap.TripFullSoapException;
import com.billetterie.partner.soap.TripNotFoundSoapException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PartnerBusinessService {

    private final PartnerTripRepository trips;
    private final PartnerBookingRepository bookings;
    private final Clock clock;
    private final long simulatedLatencyMillis;

    public PartnerBusinessService(
            PartnerTripRepository trips,
            PartnerBookingRepository bookings,
            Clock clock,
            @Value("${partner.simulated.latency-ms:0}") long simulatedLatencyMillis) {
        this.trips = trips;
        this.bookings = bookings;
        this.clock = clock;
        this.simulatedLatencyMillis = simulatedLatencyMillis;
    }

    @Transactional(readOnly = true)
    public List<PartnerTrip> searchTrips(String origin, String destination, LocalDate date) {
        if (origin == null || origin.isBlank() || destination == null || destination.isBlank() || date == null) {
            throw new InvalidDateSoapException(
                    "origine, destination et date sont obligatoires",
                    date == null ? "" : date.toString());
        }
        if (date.isBefore(LocalDate.now(clock))) {
            throw new InvalidDateSoapException("La date du trajet est déjà passée: " + date, date.toString());
        }
        applySimulatedLatency();
        OffsetDateTime start = date.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime end = date.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC);
        return trips.findAllByActiveTrueAndOriginIgnoreCaseAndDestinationIgnoreCaseAndDepartureAtGreaterThanEqualAndDepartureAtLessThanAndAvailablePlacesGreaterThanOrderByDepartureAtAsc(
                origin.trim(),
                destination.trim(),
                start,
                end,
                0);
    }

    @Transactional
    public PartnerBooking confirmBooking(
            String tripId,
            String reservationId,
            int numberOfPlaces,
            String lastName,
            String firstName,
            String email,
            String phone) {
        if (tripId == null || tripId.isBlank()
                || reservationId == null || reservationId.isBlank()
                || numberOfPlaces <= 0
                || lastName == null || lastName.isBlank()
                || firstName == null || firstName.isBlank()
                || email == null || email.isBlank()) {
            throw new InvalidPartnerRequestException("Les champs obligatoires de réservation sont invalides");
        }
        try {
            UUID.fromString(reservationId);
        } catch (IllegalArgumentException exception) {
            throw new InvalidPartnerRequestException("reservationId doit être un UUID");
        }

        applySimulatedLatency();
        var existingBooking = bookings.findByReservationId(reservationId);
        if (existingBooking.isPresent()) {
            PartnerBooking previous = existingBooking.get();
            if (previous.getTripId().equals(tripId)
                    && previous.getNumberOfPlaces() == numberOfPlaces
                    && previous.getStatus() == PartnerBookingStatus.CONFIRMEE) {
                return previous;
            }
            throw new InvalidPartnerRequestException("reservationId est déjà associé à une autre réservation");
        }

        PartnerTrip trip = trips.findForUpdateById(tripId)
                .orElseThrow(() -> new TripNotFoundSoapException(tripId));
        if (trip.getDepartureAt().isBefore(OffsetDateTime.now(clock))) {
            throw new TripNotFoundSoapException(tripId);
        }
        if (trip.getAvailablePlaces() < numberOfPlaces) {
            throw new TripFullSoapException(tripId, trip.getAvailablePlaces());
        }
        trip.reserve(numberOfPlaces);

        PartnerBooking booking = new PartnerBooking(
                "PART-" + UUID.randomUUID(),
                reservationId,
                trip.getId(),
                numberOfPlaces,
                lastName.trim(),
                firstName.trim(),
                email.trim(),
                phone == null || phone.isBlank() ? null : phone.trim(),
                clock.instant());
        return bookings.save(booking);
    }

    @Transactional
    public void cancelBooking(String partnerReference) {
        if (partnerReference == null || partnerReference.isBlank()) {
            throw new InvalidPartnerRequestException("partnerRef est obligatoire");
        }
        applySimulatedLatency();
        PartnerBooking booking = bookings.findForUpdateByPartnerReference(partnerReference)
                .orElseThrow(() -> new BookingNotFoundSoapException(partnerReference));
        if (booking.getStatus() == PartnerBookingStatus.ANNULEE) {
            throw new AlreadyCancelledSoapException(partnerReference);
        }
        PartnerTrip trip = trips.findForUpdateById(booking.getTripId())
                .orElseThrow(() -> new TripNotFoundSoapException(booking.getTripId()));
        trip.release(booking.getNumberOfPlaces());
        booking.cancel();
    }

    private void applySimulatedLatency() {
        if (simulatedLatencyMillis <= 0) {
            return;
        }
        try {
            Thread.sleep(simulatedLatencyMillis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Appel partenaire interrompu", exception);
        }
    }
}
