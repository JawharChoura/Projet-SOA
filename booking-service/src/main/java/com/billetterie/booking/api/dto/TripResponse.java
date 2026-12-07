package com.billetterie.booking.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record TripResponse(
        String id,
        String origine,
        String destination,
        OffsetDateTime departAt,
        OffsetDateTime arriveeAt,
        BigDecimal prix,
        int placesDisponibles,
        String vehicleType) {
}
