package com.billetterie.booking.api.dto;

import com.billetterie.booking.model.TravelerProfile;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TravelerResponse(
        UUID id,
        UUID userId,
        String nom,
        String prenom,
        String email,
        String telephone) {

    public static TravelerResponse from(TravelerProfile traveler) {
        return new TravelerResponse(
                traveler.getId(),
                traveler.getUserId(),
                traveler.getLastName(),
                traveler.getFirstName(),
                traveler.getEmail(),
                traveler.getPhone());
    }
}
