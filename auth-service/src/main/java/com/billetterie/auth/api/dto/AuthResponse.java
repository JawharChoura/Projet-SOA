package com.billetterie.auth.api.dto;

public record AuthResponse(String token, String type, long expiresIn, UserInfo user) {
}
