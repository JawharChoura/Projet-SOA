package com.billetterie.auth.api.dto;

import com.billetterie.auth.model.AuthUser;
import java.util.List;
import java.util.UUID;

public record PartnerAccountResponse(
        UUID id,
        String email,
        String nom,
        String prenom,
        String partnerCode,
        List<String> roles) {

    public static PartnerAccountResponse from(AuthUser user) {
        return new PartnerAccountResponse(
                user.getId(),
                user.getEmail(),
                user.getLastName(),
                user.getFirstName(),
                user.getPartnerCode(),
                user.getRoles().stream().map(Enum::name).sorted().toList());
    }
}
