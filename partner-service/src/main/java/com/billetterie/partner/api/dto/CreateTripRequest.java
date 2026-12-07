package com.billetterie.partner.api.dto;

import com.billetterie.partner.model.VehicleType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record CreateTripRequest(
        @NotBlank @Size(max = 120) String origin,
        @NotBlank @Size(max = 120) String destination,
        @NotNull @Future OffsetDateTime departureAt,
        @NotNull OffsetDateTime arrivalAt,
        @NotNull @DecimalMin("0.00") BigDecimal price,
        @Positive int capacity,
        @NotNull VehicleType vehicleType) {
}
