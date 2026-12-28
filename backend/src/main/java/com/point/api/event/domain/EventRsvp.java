package com.point.api.event.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * RSVP de um usuário a um evento (um por par evento/usuário: {@code uq_event_rsvps_user}). A escrita é um
 * upsert nativo atômico em {@code EventRsvpRepository}; a entidade serve às leituras.
 */
@Entity
@Table(name = "event_rsvps")
public class EventRsvp {

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RsvpStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EventRsvp() {
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getUserId() {
        return userId;
    }

    public RsvpStatus getStatus() {
        return status;
    }
}
