package com.point.api.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Usuário do Point. {@code preferences} (JSONB) ainda não é mapeado: o banco aplica o default {@code {}}
 * e o mapeamento entra com o módulo de perfil/preferências.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private String email;

    /** Nulo para contas sem senha (login social futuro). */
    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "instagram_handle")
    private String instagramHandle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {
    }

    /** Novo cadastro por e-mail e senha. Espera e-mail e username já normalizados. */
    public static User register(String name, String username, String email, String passwordHash, Instant now) {
        User user = new User();
        user.name = name;
        user.username = username;
        user.email = email;
        user.passwordHash = passwordHash;
        user.role = UserRole.USER;
        user.createdAt = now;
        user.updatedAt = now;
        return user;
    }

    public void changePasswordHash(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getInstagramHandle() {
        return instagramHandle;
    }

    public UserRole getRole() {
        return role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
