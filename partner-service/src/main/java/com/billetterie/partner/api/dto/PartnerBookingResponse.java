package com.billetterie.partner.api.dto;

import com.billetterie.partner.model.PartnerBooking;
import java.time.Instant;

public record PartnerBookingResponse(
        String partnerReference,
        String reservationId,
        String tripId,
        int numberOfPlaces,
        String travelerLastName,
        String travelerFirstName,
        String travelerEmail,
        String travelerPhone,
        String status,
        Instant createdAt) {

    public static PartnerBookingResponse from(PartnerBooking booking) {
        return new PartnerBookingResponse(
                booking.getPartnerReference(),
                booking.getReservationId(),
                booking.getTripId(),
                booking.getNumberOfPlaces(),
                booking.getTravelerLastName(),
                booking.getTravelerFirstName(),
                booking.getTravelerEmail(),
                booking.getTravelerPhone(),
                booking.getStatus().name(),
                booking.getCreatedAt());
    }
}
