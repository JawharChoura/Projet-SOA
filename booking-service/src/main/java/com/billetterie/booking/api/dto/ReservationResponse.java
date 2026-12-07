package com.billetterie.booking.api.dto;

import com.billetterie.booking.model.Reservation;
import java.time.Instant;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        UUID voyageurId,
        String trajetId,
        int nbPlaces,
        String statut,
        java.math.BigDecimal montant,
        Instant holdExpiresAt,
        String partnerRef,
        Instant createdAt) {

    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getTravelerId(),
                reservation.getTripId(),
                reservation.getNumberOfPlaces(),
                reservation.getStatus().name(),
                reservation.getAmount(),
                reservation.getHoldExpiresAt(),
                reservation.getPartnerReference(),
                reservation.getCreatedAt());
    }
}
