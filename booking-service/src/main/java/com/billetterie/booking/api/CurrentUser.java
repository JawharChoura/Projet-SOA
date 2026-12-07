package com.billetterie.booking.api;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

public record CurrentUser(
        UUID userId,
        String email,
        String lastName,
        String firstName,
        String phone) {

    public CurrentUser withProfileDetails(String lastName, String firstName, String phone) {
        return new CurrentUser(
                userId,
                email,
                this.lastName != null ? this.lastName : lastName,
                this.firstName != null ? this.firstName : firstName,
                this.phone != null ? this.phone : phone);
    }

    public static CurrentUser from(Jwt jwt) {
        try {
            UUID userId = UUID.fromString(jwt.getSubject());
            String email = jwt.getClaimAsString("email");
            if (email == null || email.isBlank()) {
                throw new IllegalArgumentException("email claim is missing");
            }
            return new CurrentUser(
                    userId,
                    email,
                    jwt.getClaimAsString("nom"),
                    jwt.getClaimAsString("prenom"),
                    jwt.getClaimAsString("telephone"));
        } catch (IllegalArgumentException exception) {
            throw new BookingException(HttpStatus.UNAUTHORIZED, "JWT utilisateur invalide");
        }
    }
}
