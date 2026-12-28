package com.point.api.establishment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mapeamento parcial de {@code establishments}: apenas o que os módulos atuais usam.
 * Os demais campos (coordenadas, fotos...) entram junto com o módulo de perfil B2B.
 */
@Entity
@Table(name = "establishments")
public class Establishment {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String slug;

    @Column(nullable = false)
    private String category;

    @Column(name = "price_tier", nullable = false)
    private short priceTier;

    @Column
    private String description;

    @Column(nullable = false)
    private String address;

    @Column
    private String neighborhood;

    @Column(nullable = false)
    private String city;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 2)
    private String state;

    @Column(nullable = false)
    private String timezone;

    /** Ambiências marcadas pelo dono (JSONB array): agitado, musica_ao_vivo, intimista... */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ambience_tags", nullable = false)
    private List<String> ambienceTags = new ArrayList<>();

    @Column(name = "instagram_handle")
    private String instagramHandle;

    /** Cardápio externo (link/arquivo), opcional. */
    @Column(name = "menu_url")
    private String menuUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_status", nullable = false)
    private SubscriptionStatus subscriptionStatus;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Establishment() {
    }

    /**
     * Aplica o perfil já validado pelo serviço (campos opcionais podem ser nulos para limpar).
     * O slug não muda: o link público não pode quebrar por causa de uma renomeação.
     */
    public void updateProfile(String name, String description, String neighborhood, String address, String menuUrl,
                              String instagramHandle, List<String> ambienceTags, String category, String timezone,
                              Instant now) {
        this.name = name;
        this.description = description;
        this.neighborhood = neighborhood;
        this.address = address;
        this.menuUrl = menuUrl;
        this.instagramHandle = instagramHandle;
        this.ambienceTags = new ArrayList<>(ambienceTags);
        this.category = category;
        this.timezone = timezone;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getCategory() {
        return category;
    }

    /** 1 = $, 2 = $$, 3 = $$$. */
    public int getPriceTier() {
        return priceTier;
    }

    public String getDescription() {
        return description;
    }

    public String getAddress() {
        return address;
    }

    public String getNeighborhood() {
        return neighborhood;
    }

    public List<String> getAmbienceTags() {
        return ambienceTags;
    }

    public String getInstagramHandle() {
        return instagramHandle;
    }

    public String getMenuUrl() {
        return menuUrl;
    }

    public String getCity() {
        return city;
    }

    public String getState() {
        return state;
    }

    public ZoneId getZoneId() {
        return ZoneId.of(timezone);
    }

    public SubscriptionStatus getSubscriptionStatus() {
        return subscriptionStatus;
    }
}
