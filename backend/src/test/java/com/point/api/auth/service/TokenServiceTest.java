package com.point.api.auth.service;

import com.point.api.common.security.JwtConfig;
import com.point.api.common.security.JwtProperties;
import com.point.api.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Emissão/validação de JWT com o codec real (sem Spring nem I/O). Migrado do antigo AuthServiceTest. */
class TokenServiceTest {

    private static final JwtProperties JWT = new JwtProperties(
            "test-secret-with-at-least-32-bytes-long!!", "point-api", Duration.ofHours(24));

    private final JwtConfig jwtConfig = new JwtConfig();
    private final JwtDecoder decoder = jwtConfig.jwtDecoder(JWT);
    private final TokenService tokenService = new TokenService(jwtConfig.jwtEncoder(JWT), JWT, Clock.systemUTC());

    private static User usuario(String username) {
        User user = User.register("Ana", username, "ana@exemplo.com", "{bcrypt}x", Instant.now());
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }

    @Test
    void deveEmitirTokenComSubjectRolesEUsernameQuandoUsuarioForValido() {
        // Arrange
        User ana = usuario("ana");

        // Act
        Jwt jwt = decoder.decode(tokenService.issue(ana).value());

        // Assert
        assertEquals(ana.getId().toString(), jwt.getSubject());
        assertEquals(java.util.List.of("USER"), jwt.getClaimAsStringList("roles"));
        assertEquals("ana", jwt.getClaimAsString("username"));
    }

    @Test
    void deveRejeitarTokenQuandoAssinaturaForAdulterada() {
        // Arrange
        String[] partes = tokenService.issue(usuario("ana")).value().split("\\.");
        String forjado = partes[0] + "." + partes[1] + "." + new StringBuilder(partes[2]).reverse();

        // Act + Assert
        assertThrows(RuntimeException.class, () -> decoder.decode(forjado));
    }

    @Test
    void deveRejeitarTokenQuandoEmissorForDiferente() {
        // Arrange
        JwtProperties outro = new JwtProperties(JWT.secret(), "outro-emissor", JWT.ttl());
        String token = new TokenService(jwtConfig.jwtEncoder(outro), outro, Clock.systemUTC())
                .issue(usuario("ana")).value();

        // Act + Assert
        assertThrows(RuntimeException.class, () -> decoder.decode(token));
    }
}
