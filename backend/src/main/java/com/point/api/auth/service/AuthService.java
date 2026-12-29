package com.point.api.auth.service;

import com.point.api.auth.web.dto.AuthResponse;
import com.point.api.auth.web.dto.LoginRequest;
import com.point.api.auth.web.dto.RegisterRequest;
import com.point.api.auth.web.dto.UserResponse;
import com.point.api.common.error.ApiException;
import com.point.api.user.domain.User;
import com.point.api.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    /** Limite de entrada do BCrypt. */
    static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final Clock clock;
    /** Hash descartável: comparado quando o e-mail não existe, para o tempo de resposta não revelar contas. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       TokenService tokenService, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("point-dummy-password-for-timing");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String username = request.username().strip().toLowerCase(Locale.ROOT);
        if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw ApiException.badRequest("PASSWORD_TOO_LONG", "A senha excede o tamanho máximo permitido.");
        }
        if (userRepository.existsByNormalizedEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Este e-mail já está cadastrado.");
        }
        if (userRepository.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Este nome de usuário já está em uso.");
        }

        User user;
        try {
            user = userRepository.saveAndFlush(User.register(request.name().strip(), username, email,
                    passwordEncoder.encode(request.password()), clock.instant()));
        } catch (DataIntegrityViolationException ex) {
            // Cadastros simultâneos passam pelos exists* acima; os índices únicos são a barreira final.
            throw uniqueViolation(ex);
        }
        return authenticated(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        // O BCrypt ignora o que passa de 72 bytes: sem isto, "senha certa + sufixo" autenticaria.
        if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            passwordEncoder.matches("point-dummy-password-for-timing", dummyHash);
            throw invalidCredentials();
        }
        Optional<User> found = userRepository.findByNormalizedEmail(normalizeEmail(request.email()));
        String hash = found.map(User::getPasswordHash).orElse(null);

        if (hash == null) {
            passwordEncoder.matches(request.password(), dummyHash);
            throw invalidCredentials();
        }
        if (!passwordEncoder.matches(request.password(), hash)) {
            throw invalidCredentials();
        }

        User user = found.get();
        if (passwordEncoder.upgradeEncoding(hash)) {
            user.changePasswordHash(passwordEncoder.encode(request.password()), clock.instant());
        }
        return authenticated(user);
    }

    @Transactional(readOnly = true)
    public UserResponse me(UUID userId) {
        return userRepository.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND",
                        "Usuário do token não encontrado."));
    }

    private AuthResponse authenticated(User user) {
        IssuedToken token = tokenService.issue(user);
        return AuthResponse.bearer(token.value(), token.expiresAt(), UserResponse.from(user));
    }

    /** Traduz a violação dos índices únicos de users; qualquer outra violação segue como está. */
    private static RuntimeException uniqueViolation(DataIntegrityViolationException ex) {
        for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
            String message = t.getMessage();
            if (message == null) {
                continue;
            }
            if (message.contains("ux_users_email_lower")) {
                return new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Este e-mail já está cadastrado.");
            }
            if (message.contains("ux_users_username")) {
                return new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Este nome de usuário já está em uso.");
            }
        }
        return ex;
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    /** Mesma mensagem para e-mail inexistente e senha errada. */
    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "E-mail ou senha inválidos.");
    }
}
