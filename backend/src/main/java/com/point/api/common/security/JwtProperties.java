package com.point.api.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;

/**
 * @param secret  chave HS256 (mínimo 32 bytes)
 * @param issuer  valor do claim {@code iss}, validado na leitura do token
 * @param ttl     validade do access token
 */
@Validated
@ConfigurationProperties("point.security.jwt")
public record JwtProperties(@NotBlank String secret, @NotBlank String issuer, @NotNull Duration ttl) {
}
