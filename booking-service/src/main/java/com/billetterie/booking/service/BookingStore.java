package com.billetterie.booking.service;

import com.billetterie.booking.api.BookingException;
import com.billetterie.booking.api.CurrentUser;
import com.billetterie.booking.integration.soap.PartnerTripData;
import com.billetterie.booking.model.PartnerTrip;
import com.billetterie.booking.model.Reservation;
import com.billetterie.booking.model.ReservationStatus;
import com.billetterie.booking.model.Ticket;
import com.billetterie.booking.model.TravelerProfile;
import com.billetterie.booking.repository.BookingReservationRepository;
import com.billetterie.booking.repository.PartnerTripRepository;
import com.billetterie.booking.repository.TicketRepository;
import com.billetterie.booking.repository.TravelerProfileRepository;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingStore {

    private final PartnerTripRepository tripRepository;
    private final TravelerProfileRepository travelerRepository;
    private final BookingReservationRepository reservationRepository;
    private final TicketRepository ticketRepository;
    private final TicketQrCodeService ticketQrCodeService;
    private final Clock clock;

    public BookingStore(
            PartnerTripRepository tripRepository,
            TravelerProfileRepository travelerRepository,
            BookingReservationRepository reservationRepository,
            TicketRepository ticketRepository,
            TicketQrCodeService ticketQrCodeService,
            Clock clock) {
        this.tripRepository = tripRepository;
        this.travelerRepository = travelerRepository;
        this.reservationRepository = reservationRepository;
        this.ticketRepository = ticketRepository;
        this.ticketQrCodeService = ticketQrCodeService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<PartnerTrip> findTrip(String tripId) {
        return tripRepository.findById(tripId);
    }

    @Transactional
    public void cacheTrips(List<PartnerTripData> trips) {
        for (PartnerTripData data : trips) {
            Optional<PartnerTrip> existing = tripRepository.findById(data.id());
            PartnerTrip trip;
            if (existing.isPresent()) {
                trip = existing.get();
                trip.refresh(data.partnerCode(), data.origin(), data.destination(), data.departureAt(),
                        data.arrivalAt(), data.price(), data.availablePlaces());
            } else {
                trip = new PartnerTrip(
                        data.id(), data.partnerCode(), data.origin(), data.destination(),
                        data.departureAt(), data.arrivalAt(), data.price(), data.availablePlaces());
            }
            tripRepository.save(trip);
        }
    }

    public TravelerProfile findOrCreateTraveler(CurrentUser user) {
        Optional<TravelerProfile> existing = travelerRepository.findByUserId(user.userId());
        if (existing.isPresent()) {
            TravelerProfile traveler = existing.get();
            traveler.fillMissingDetails(user.lastName(), user.firstName(), user.phone());
            return travelerRepository.save(traveler);
        }
        try {
            return travelerRepository.saveAndFlush(new TravelerProfile(
                    user.userId(), user.lastName(), user.firstName(), user.email(), user.phone(), clock.instant()));
        } catch (DataIntegrityViolationException exception) {
            return travelerRepository.findByUserId(user.userId())
                    .orElseThrow(() -> new BookingException(
                            HttpStatus.CONFLICT, "Impossible de créer le profil voyageur"));
        }
    }

    @Transactional
    public Reservation saveReservation(Reservation reservation) {
        return reservationRepository.saveAndFlush(reservation);
    }

    @Transactional(readOnly = true)
    public Optional<Reservation> findOwnedReservation(UUID reservationId, UUID userId) {
        return travelerRepository.findByUserId(userId)
                .flatMap(traveler -> reservationRepository.findByIdAndTravelerId(reservationId, traveler.getId()));
    }

    @Transactional
    public ConfirmedBooking confirmAndIssueTicket(
            UUID reservationId,
            UUID userId,
            String partnerReference,
            String paymentMethod,
            String paymentReference) {
        Reservation reservation = findOwnedReservation(reservationId, userId)
                .orElseThrow(() -> new BookingException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
        if (reservation.getStatus() != ReservationStatus.EN_ATTENTE) {
            throw new BookingException(HttpStatus.CONFLICT, "La réservation n'est plus en attente");
        }
        reservation.confirm(partnerReference, paymentMethod, paymentReference);

        Ticket existingTicket = ticketRepository.findByReservationId(reservationId).orElse(null);
        Ticket ticket;
        if (existingTicket == null) {
            TicketQrCodeService.TicketDetails details = ticketQrCodeService.createDetails(reservation);
            ticket = ticketRepository.save(new Ticket(
                    reservationId, details.number(), details.qrCodeBase64(), clock.instant()));
        } else {
            ticket = existingTicket;
        }
        reservationRepository.saveAndFlush(reservation);
        return new ConfirmedBooking(reservation, ticket);
    }

    @Transactional
    public Reservation cancelReservation(UUID reservationId, UUID userId, boolean inventoryReleased) {
        Reservation reservation = findOwnedReservation(reservationId, userId)
                .orElseThrow(() -> new BookingException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
        if (reservation.getStatus() == ReservationStatus.ANNULEE
                || reservation.getStatus() == ReservationStatus.EXPIREE) {
            throw new BookingException(HttpStatus.CONFLICT, "La réservation est déjà fermée");
        }
        reservation.cancel(inventoryReleased);
        return reservationRepository.saveAndFlush(reservation);
    }

    @Transactional
    public Optional<Reservation> expireReservation(UUID reservationId) {
        Optional<Reservation> optionalReservation = reservationRepository.findById(reservationId);
        if (optionalReservation.isEmpty()) {
            return Optional.empty();
        }
        Reservation reservation = optionalReservation.get();
        if (reservation.getStatus() != ReservationStatus.EN_ATTENTE
                || reservation.getHoldExpiresAt().isAfter(clock.instant())) {
            return Optional.empty();
        }
        reservation.expire();
        return Optional.of(reservationRepository.saveAndFlush(reservation));
    }

    @Transactional(readOnly = true)
    public List<Reservation> findExpiredPendingReservations() {
        return reservationRepository.findAllByStatusAndHoldExpiresAtLessThanEqual(
                ReservationStatus.EN_ATTENTE, clock.instant());
    }

    @Transactional(readOnly = true)
    public List<Reservation> findCancelledReservationsWithUnreleasedInventory() {
        return reservationRepository.findAllByStatusAndInventoryReleasedFalse(ReservationStatus.ANNULEE);
    }

    @Transactional
    public void markInventoryReleased(UUID reservationId) {
        reservationRepository.findById(reservationId).ifPresent(reservation -> {
            if (reservation.getStatus() == ReservationStatus.ANNULEE) {
                reservation.markInventoryReleased();
                reservationRepository.saveAndFlush(reservation);
            }
        });
    }

    @Transactional(readOnly = true)
    public Optional<TravelerProfile> findTraveler(UUID userId) {
        return travelerRepository.findByUserId(userId);
    }

    @Transactional(readOnly = true)
    public Optional<Ticket> findOwnedTicket(UUID reservationId, UUID userId) {
        return findOwnedReservation(reservationId, userId)
                .filter(reservation -> reservation.getStatus() == ReservationStatus.CONFIRMEE)
                .flatMap(reservation -> ticketRepository.findByReservationId(reservation.getId()));
    }

    public record ConfirmedBooking(Reservation reservation, Ticket ticket) {
    }
}
