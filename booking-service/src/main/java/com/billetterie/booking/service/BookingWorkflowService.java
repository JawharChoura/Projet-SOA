package com.billetterie.booking.service;

import com.billetterie.booking.api.BookingException;
import com.billetterie.booking.api.CurrentUser;
import com.billetterie.booking.api.DownstreamServiceException;
import com.billetterie.booking.api.dto.ConfirmReservationRequest;
import com.billetterie.booking.api.dto.CreateReservationRequest;
import com.billetterie.booking.api.dto.ReservationResponse;
import com.billetterie.booking.api.dto.TicketResponse;
import com.billetterie.booking.api.dto.TravelerResponse;
import com.billetterie.booking.integration.grpc.PlaceInventoryClient;
import com.billetterie.booking.integration.soap.PartnerBookingResult;
import com.billetterie.booking.integration.soap.PartnerSoapClient;
import com.billetterie.booking.model.PartnerTrip;
import com.billetterie.booking.model.Reservation;
import com.billetterie.booking.model.ReservationStatus;
import com.billetterie.booking.model.Ticket;
import com.billetterie.booking.model.TravelerProfile;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

@Service
public class BookingWorkflowService {

    private static final Logger logger = LoggerFactory.getLogger(BookingWorkflowService.class);

    private final BookingStore bookingStore;
    private final TripSearchService tripSearchService;
    private final PlaceInventoryClient placeInventoryClient;
    private final PartnerSoapClient partnerSoapClient;
    private final Clock clock;
    private final int maxPlacesPerReservation;

    public BookingWorkflowService(
            BookingStore bookingStore,
            TripSearchService tripSearchService,
            PlaceInventoryClient placeInventoryClient,
            PartnerSoapClient partnerSoapClient,
            Clock clock,
            @Value("${booking.reservation.max-places:6}") int maxPlacesPerReservation) {
        this.bookingStore = bookingStore;
        this.tripSearchService = tripSearchService;
        this.placeInventoryClient = placeInventoryClient;
        this.partnerSoapClient = partnerSoapClient;
        this.clock = clock;
        this.maxPlacesPerReservation = maxPlacesPerReservation;
    }

    public ReservationResponse createReservation(CurrentUser user, CreateReservationRequest request) {
        if (request.getNbPlaces() > maxPlacesPerReservation) {
            throw new BookingException(HttpStatus.BAD_REQUEST,
                    "nbPlaces dépasse la limite de " + maxPlacesPerReservation);
        }
        PartnerTrip trip = tripSearchService.requireCachedTrip(request.getTrajetId());
        placeInventoryClient.ensureInventory(trip.getId(), trip.getPartnerAvailablePlaces());

        UUID reservationId = UUID.randomUUID();
        var hold = placeInventoryClient.holdPlaces(trip.getId(), reservationId.toString(), request.getNbPlaces());
        if (!hold.getSuccess()) {
            throw new BookingException(HttpStatus.CONFLICT, "Les places n'ont pas pu être retenues");
        }

        try {
            CurrentUser profileUser = user.withProfileDetails(
                    request.getNom(), request.getPrenom(), request.getTelephone());
            TravelerProfile traveler = bookingStore.findOrCreateTraveler(profileUser);
            Reservation reservation = new Reservation(
                    reservationId,
                    traveler.getId(),
                    trip.getId(),
                    request.getNbPlaces(),
                    trip.getPrice().multiply(BigDecimal.valueOf(request.getNbPlaces())),
                    Instant.ofEpochMilli(hold.getExpiresAtMs()),
                    clock.instant());
            return ReservationResponse.from(bookingStore.saveReservation(reservation));
        } catch (BookingException | DataAccessException exception) {
            compensateHold(reservationId, exception);
            throw exception;
        }
    }

    public ReservationResponse getReservation(UUID reservationId, CurrentUser user) {
        return ReservationResponse.from(requireOwnedReservation(reservationId, user));
    }

    public void cancelReservation(UUID reservationId, CurrentUser user) {
        Reservation reservation = requireOwnedReservation(reservationId, user);
        if (reservation.getStatus() == ReservationStatus.ANNULEE
                || reservation.getStatus() == ReservationStatus.EXPIREE) {
            throw new BookingException(HttpStatus.CONFLICT, "La réservation est déjà annulée ou expirée");
        }

        if (reservation.getStatus() == ReservationStatus.CONFIRMEE
                && reservation.getPartnerReference() != null) {
            partnerSoapClient.cancelBooking(reservation.getPartnerReference());
            bookingStore.cancelReservation(reservationId, user.userId(), false);
            try {
                placeInventoryClient.releasePlaces(reservationId.toString());
                bookingStore.markInventoryReleased(reservationId);
            } catch (BookingException | DownstreamServiceException exception) {
                logger.warn("Reservation {} cancelled at partner but inventory release is pending", reservationId);
                throw new DownstreamServiceException(
                        "Réservation annulée chez le partenaire; libération des places en attente", exception);
            }
            return;
        }

        placeInventoryClient.releasePlaces(reservationId.toString());
        bookingStore.cancelReservation(reservationId, user.userId(), true);
    }

    public ReservationResponse confirmReservation(
            UUID reservationId,
            CurrentUser user,
            ConfirmReservationRequest request) {
        Reservation reservation = requireOwnedReservation(reservationId, user);
        if (reservation.getStatus() != ReservationStatus.EN_ATTENTE) {
            throw new BookingException(HttpStatus.CONFLICT, "La réservation n'est plus en attente");
        }
        if (!clock.instant().isBefore(reservation.getHoldExpiresAt())) {
            placeInventoryClient.releasePlaces(reservationId.toString());
            bookingStore.expireReservation(reservationId);
            throw new BookingException(HttpStatus.CONFLICT, "La retenue de places a expiré");
        }

        TravelerProfile traveler = bookingStore.findTraveler(user.userId())
                .orElseThrow(() -> new BookingException(HttpStatus.NOT_FOUND, "Profil voyageur introuvable"));
        PartnerBookingResult partnerResult = partnerSoapClient.confirmBooking(
                reservation.getTripId(),
                reservation.getId().toString(),
                reservation.getNumberOfPlaces(),
                traveler);

        try {
            placeInventoryClient.confirmHold(reservationId.toString());
        } catch (BookingException | DownstreamServiceException exception) {
            compensatePartnerConfirmation(partnerResult.partnerReference(), exception);
            throw exception;
        }

        try {
            BookingStore.ConfirmedBooking confirmed = bookingStore.confirmAndIssueTicket(
                    reservationId,
                    user.userId(),
                    partnerResult.partnerReference(),
                    request == null ? null : request.getPaymentMethod(),
                    request == null ? null : request.getPaymentReference());
            return ReservationResponse.from(confirmed.reservation());
        } catch (DataAccessException exception) {
            compensateConfirmedBooking(reservationId, partnerResult.partnerReference(), exception);
            throw new DownstreamServiceException(
                    "La confirmation externe a réussi mais l'enregistrement local a échoué", exception);
        } catch (BookingException exception) {
            if (exception.getStatus().is5xxServerError()) {
                compensateConfirmedBooking(reservationId, partnerResult.partnerReference(), exception);
            }
            throw exception;
        }
    }

    public TicketResponse getTicket(UUID reservationId, CurrentUser user) {
        Ticket ticket = bookingStore.findOwnedTicket(reservationId, user.userId())
                .orElseThrow(() -> new BookingException(HttpStatus.NOT_FOUND, "Billet introuvable"));
        return TicketResponse.from(ticket);
    }

    public TravelerResponse getTraveler(CurrentUser user) {
        TravelerProfile traveler = bookingStore.findTraveler(user.userId())
                .orElseThrow(() -> new BookingException(HttpStatus.NOT_FOUND, "Profil voyageur introuvable"));
        return TravelerResponse.from(traveler);
    }

    private Reservation requireOwnedReservation(UUID reservationId, CurrentUser user) {
        return bookingStore.findOwnedReservation(reservationId, user.userId())
                .orElseThrow(() -> new BookingException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
    }

    private void compensateHold(UUID reservationId, RuntimeException originalFailure) {
        try {
            placeInventoryClient.releasePlaces(reservationId.toString());
        } catch (BookingException | DownstreamServiceException releaseFailure) {
            DownstreamServiceException exception = new DownstreamServiceException(
                    "Échec de réservation et impossible de libérer la retenue", releaseFailure);
            exception.addSuppressed(originalFailure);
            throw exception;
        }
    }

    private void compensatePartnerConfirmation(String partnerReference, RuntimeException originalFailure) {
        try {
            partnerSoapClient.cancelBooking(partnerReference);
        } catch (DownstreamServiceException cancellationFailure) {
            DownstreamServiceException exception = new DownstreamServiceException(
                    "La confirmation des places a échoué et l'annulation partenaire a échoué",
                    cancellationFailure);
            exception.addSuppressed(originalFailure);
            throw exception;
        }
    }
//
    private void compensateConfirmedBooking(
            UUID reservationId,
            String partnerReference,
            RuntimeException originalFailure) {
        try {
            partnerSoapClient.cancelBooking(partnerReference);
        } catch (DownstreamServiceException cancellationFailure) {
            DownstreamServiceException exception = new DownstreamServiceException(
                    "Échec local et impossible d'annuler la réservation partenaire", cancellationFailure);
            exception.addSuppressed(originalFailure);
            throw exception;
        }
        try {
            placeInventoryClient.releasePlaces(reservationId.toString());
        } catch (BookingException | DownstreamServiceException releaseFailure) {
            DownstreamServiceException exception = new DownstreamServiceException(
                    "Échec local et impossible de libérer les places", releaseFailure);
            exception.addSuppressed(originalFailure);
            throw exception;
        }
    }
}
