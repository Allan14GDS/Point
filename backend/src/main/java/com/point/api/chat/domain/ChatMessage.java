package com.point.api.chat.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Mensagem do chat de um estabelecimento numa noite operacional.
 * Nunca é removida fisicamente: moderação usa {@code is_deleted}; o encerramento do chat só bloqueia escrita.
 */
@Entity
@Table(name = "chat_messages")
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "establishment_id", nullable = false, updatable = false)
    private UUID establishmentId;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "operational_date", nullable = false, updatable = false)
    private LocalDate operationalDate;

    @Column(nullable = false, updatable = false, length = 1000)
    private String content;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ChatMessage() {
    }

    public ChatMessage(UUID establishmentId, UUID userId, LocalDate operationalDate, String content, Instant createdAt) {
        this.establishmentId = establishmentId;
        this.userId = userId;
        this.operationalDate = operationalDate;
        this.content = content;
        this.createdAt = createdAt;
    }

    public void softDelete(Instant when) {
        this.deleted = true;
        this.deletedAt = when;
    }

    public Long getId() {
        return id;
    }

    public UUID getEstablishmentId() {
        return establishmentId;
    }

    public UUID getUserId() {
        return userId;
    }

    public LocalDate getOperationalDate() {
        return operationalDate;
    }

    public String getContent() {
        return content;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
