package com.point.api.event.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Evento, line-up ou promoção de um estabelecimento ({@code events_and_promos}). Somente leitura por ora:
 * o cadastro pelo dono entra com o painel B2B.
 *
 * <p>Vigente = ainda não terminou. Sem {@code ends_at}, considera-se que dura
 * {@link #OPEN_ENDED_DURATION} a partir do início.
 */
@Entity
@Table(name = "events_and_promos")
public class EventPromo {

    /** Duração presumida de um evento sem horário de término. */
    public static final Duration OPEN_ENDED_DURATION = Duration.ofHours(6);

    @Id
    private UUID id;

    @Column(name = "establishment_id", nullable = false)
    private UUID establishmentId;

    @Column(nullable = false)
    private String title;

    @Column
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventType type;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "banner_url")
    private String bannerUrl;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected EventPromo() {
    }

    /** Novo evento/promo (cadastrado pelo dono). Datas já validadas pelo serviço. */
    public static EventPromo create(UUID establishmentId, String title, String description, EventType type,
                                    Instant startsAt, Instant endsAt, String bannerUrl) {
        EventPromo e = new EventPromo();
        e.id = UUID.randomUUID();
        e.establishmentId = establishmentId;
        e.title = title;
        e.description = description;
        e.type = type;
        e.startsAt = startsAt;
        e.endsAt = endsAt;
        e.bannerUrl = bannerUrl;
        return e;
    }

    /** Regra de vigência (espelhada nas consultas {@code findCurrent}/{@code findFeaturedCandidates}). */
    public boolean isCurrent(Instant now) {
        Instant end = endsAt != null ? endsAt : startsAt.plus(OPEN_ENDED_DURATION);
        return end.isAfter(now);
    }

    public UUID getId() {
        return id;
    }

    public UUID getEstablishmentId() {
        return establishmentId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public EventType getType() {
        return type;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public String getBannerUrl() {
        return bannerUrl;
    }
}
