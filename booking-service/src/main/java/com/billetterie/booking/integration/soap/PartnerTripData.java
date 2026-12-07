package com.billetterie.booking.integration.soap;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PartnerTripData(
        String id,
        String partnerCode,
        String origin,
        String destination,
        OffsetDateTime departureAt,
        OffsetDateTime arrivalAt,
        BigDecimal price,
        int availablePlaces,
        String vehicleType) {
}
