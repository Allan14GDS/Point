package com.point.api.auth.web.dto;

import java.time.Instant;

/** Envie {@code Authorization: Bearer <accessToken>} nas requisições autenticadas. */
public record AuthResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        UserResponse user) {

    public static AuthResponse bearer(String accessToken, Instant expiresAt, UserResponse user) {
        return new AuthResponse(accessToken, "Bearer", expiresAt, user);
    }
}
