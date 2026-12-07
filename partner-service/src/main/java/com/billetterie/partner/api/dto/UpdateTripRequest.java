package com.billetterie.partner.api.dto;

import com.billetterie.partner.model.VehicleType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record UpdateTripRequest(
        @NotBlank @Size(max = 120) String origin,
        @NotBlank @Size(max = 120) String destination,
        @NotNull @Future(message = "La date de départ doit être dans le futur.") OffsetDateTime departureAt,
        @NotNull OffsetDateTime arrivalAt,
        @NotNull @DecimalMin("0.00") BigDecimal price,
        @NotNull VehicleType vehicleType) {
}
