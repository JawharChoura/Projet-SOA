package com.billetterie.booking.api.dto;

import com.billetterie.booking.model.Ticket;
import java.time.Instant;
import java.util.UUID;

public record TicketResponse(
        UUID id,
        UUID reservationId,
        String numero,
        String qrCode,
        Instant emisLe) {

    public static TicketResponse from(Ticket ticket) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getReservationId(),
                ticket.getNumber(),
                ticket.getQrCode(),
                ticket.getIssuedAt());
    }
}
