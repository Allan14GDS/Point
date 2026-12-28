package com.point.api.checkin.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Check-in estilo feed: a pessoa diz onde está (sem GPS). Um por usuário, local e noite operacional
 * (constraint {@code uq_checkins_user_place_night}), com vibe da noite opcional (tags + legenda).
 */
@Entity
@Table(name = "checkins")
public class Checkin {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "establishment_id", nullable = false, updatable = false)
    private UUID establishmentId;

    @Column(name = "operational_date", nullable = false, updatable = false)
    private LocalDate operationalDate;

    @Column(name = "is_anonymous", nullable = false, updatable = false)
    private boolean anonymous;

    /** Tags de {@link VibeTags#ALLOWED} (JSONB array). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "vibe_tags", nullable = false, updatable = false)
    private List<String> vibeTags = new ArrayList<>();

    @Column(length = 280, updatable = false)
    private String caption;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Checkin() {
    }

    public Checkin(UUID userId, UUID establishmentId, LocalDate operationalDate, boolean anonymous,
                   List<String> vibeTags, String caption, Instant createdAt) {
        this.vibeTags = new ArrayList<>(vibeTags);
        this.caption = caption;
        this.userId = userId;
        this.establishmentId = establishmentId;
        this.operationalDate = operationalDate;
        this.anonymous = anonymous;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getEstablishmentId() {
        return establishmentId;
    }

    public LocalDate getOperationalDate() {
        return operationalDate;
    }

    public boolean isAnonymous() {
        return anonymous;
    }

    public List<String> getVibeTags() {
        return vibeTags;
    }

    public String getCaption() {
        return caption;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
