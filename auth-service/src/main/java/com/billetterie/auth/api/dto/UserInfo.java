package com.billetterie.auth.api.dto;

import com.billetterie.auth.model.AuthUser;
import java.util.List;
import java.util.UUID;

public record UserInfo(
        UUID id,
        String email,
        String nom,
        String prenom,
        List<String> roles) {

    public static UserInfo from(AuthUser user) {
        return new UserInfo(
                user.getId(),
                user.getEmail(),
                user.getLastName(),
                user.getFirstName(),
                user.getRoles().stream().map(Enum::name).sorted().toList());
    }
}
