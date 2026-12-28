package com.point.api.establishment.web.dto;

import com.point.api.checkin.service.CheckinStats;
import com.point.api.establishment.domain.Establishment;

import java.util.List;
import java.util.UUID;

/** Página do point: tudo do resumo (mesmos nomes de campo) + endereço, cardápio, grade semanal e exceção da noite. */
public record EstablishmentDetailResponse(
        UUID id,
        String name,
        String slug,
        String category,
        int priceTier,
        String neighborhood,
        String city,
        String state,
        String timezone,
        List<String> ambienceTags,
        OperatingStatusResponse status,
        int checkinCount,
        boolean checkedIn,
        boolean checkedInAnonymously,
        String description,
        String address,
        String instagramHandle,
        String menuUrl,
        List<RegularHoursResponse> regularHours,
        TonightOverrideResponse tonightOverride) {

    public static EstablishmentDetailResponse from(Establishment e, OperatingStatusResponse status, CheckinStats stats,
                                                   List<RegularHoursResponse> regularHours,
                                                   TonightOverrideResponse tonightOverride) {
        return new EstablishmentDetailResponse(e.getId(), e.getName(), e.getSlug(), e.getCategory(), e.getPriceTier(),
                e.getNeighborhood(), e.getCity(), e.getState(), e.getZoneId().getId(), e.getAmbienceTags(), status,
                stats.count(), stats.checkedIn(), stats.anonymous(), e.getDescription(), e.getAddress(),
                e.getInstagramHandle(), e.getMenuUrl(), regularHours, tonightOverride);
    }
}
