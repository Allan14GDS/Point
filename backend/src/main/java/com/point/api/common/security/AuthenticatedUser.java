package com.point.api.common.security;

import com.point.api.common.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/** Extrai o id do usuário autenticado (claim {@code sub}) do JWT validado. */
public final class AuthenticatedUser {

    private AuthenticatedUser() {
    }

    public static UUID id(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (RuntimeException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN_SUBJECT", "Token sem usuário válido.");
        }
    }
}
