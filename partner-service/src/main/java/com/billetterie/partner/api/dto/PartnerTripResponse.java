package com.billetterie.partner.api.dto;

import com.billetterie.partner.model.PartnerTrip;
import com.billetterie.partner.model.VehicleType;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PartnerTripResponse(
        String id,
        String partnerCode,
        String origin,
        String destination,
        OffsetDateTime departureAt,
        OffsetDateTime arrivalAt,
        BigDecimal price,
        int capacity,
        int availablePlaces,
        boolean active,
        VehicleType vehicleType) {

    public static PartnerTripResponse from(PartnerTrip trip) {
        return new PartnerTripResponse(
                trip.getId(),
                trip.getPartnerCode(),
                trip.getOrigin(),
                trip.getDestination(),
                trip.getDepartureAt(),
                trip.getArrivalAt(),
                trip.getPrice(),
                trip.getCapacity(),
                trip.getAvailablePlaces(),
                trip.isActive(),
                trip.getVehicleType());
    }
}
