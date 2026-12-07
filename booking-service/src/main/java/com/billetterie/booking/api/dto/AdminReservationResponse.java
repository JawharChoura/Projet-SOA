package com.billetterie.booking.api.dto;

import com.billetterie.booking.model.Reservation;
import com.billetterie.booking.model.Ticket;
import com.billetterie.booking.model.TravelerProfile;
import java.time.Instant;
import java.util.UUID;

public record AdminReservationResponse(
        UUID id,
        String trajetId,
        int nbPlaces,
        String statut,
        java.math.BigDecimal montant,
        Instant holdExpiresAt,
        String partnerRef,
        Instant createdAt,
        String voyageurNom,
        String voyageurPrenom,
        String voyageurEmail,
        String voyageurTelephone,
        TicketResponse billet) {

    public static AdminReservationResponse from(
            Reservation reservation,
            TravelerProfile traveler,
            Ticket ticket) {
        return new AdminReservationResponse(
                reservation.getId(),
                reservation.getTripId(),
                reservation.getNumberOfPlaces(),
                reservation.getStatus().name(),
                reservation.getAmount(),
                reservation.getHoldExpiresAt(),
                reservation.getPartnerReference(),
                reservation.getCreatedAt(),
                traveler.getLastName(),
                traveler.getFirstName(),
                traveler.getEmail(),
                traveler.getPhone(),
                ticket == null ? null : TicketResponse.from(ticket));
    }
}
