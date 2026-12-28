package com.point.api.establishment.web.dto;

import com.point.api.checkin.service.CheckinStats;
import com.point.api.establishment.domain.Establishment;

import java.util.List;
import java.util.UUID;

/** Card do estabelecimento (Home e cabeçalho do chat), já com o status do chat calculado no backend. */
public record EstablishmentSummaryResponse(
        UUID id,
        String name,
        String slug,
        String category,
        int priceTier,
        String neighborhood,
        String city,
        String state,
        /** Fuso IANA do local (ex.: America/Recife): horários do status devem ser exibidos nele. */
        String timezone,
        List<String> ambienceTags,
        OperatingStatusResponse status,
        /** Pessoas com check-in na noite operacional atual (inclui anônimos). */
        int checkinCount,
        /** O usuário logado já fez check-in nesta noite (falso para visitante). */
        boolean checkedIn,
        boolean checkedInAnonymously,
        /** Evento/promo em destaque (hoje ou próximo), ou nulo. */
        FeaturedEventResponse featuredEvent) {

    public static EstablishmentSummaryResponse from(Establishment e, OperatingStatusResponse status,
                                                    CheckinStats stats, FeaturedEventResponse featuredEvent) {
        return new EstablishmentSummaryResponse(e.getId(), e.getName(), e.getSlug(), e.getCategory(),
                e.getPriceTier(), e.getNeighborhood(), e.getCity(), e.getState(),
                e.getZoneId().getId(), e.getAmbienceTags(), status, stats.count(), stats.checkedIn(), stats.anonymous(),
                featuredEvent);
    }
}
