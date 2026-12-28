package com.point.api.establishment.web.dto;

import com.point.api.event.domain.EventType;
import com.point.api.event.service.FeaturedEvent;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

/** Destaque do card da Home: primeiro evento/promo vigente dos próximos 7 dias (horários no fuso do local). */
public record FeaturedEventResponse(UUID id, String title, EventType type, OffsetDateTime startsAt, OffsetDateTime endsAt) {

    public static FeaturedEventResponse from(FeaturedEvent e, ZoneId zone) {
        return new FeaturedEventResponse(e.id(), e.title(), e.type(), e.startsAt().atZone(zone).toOffsetDateTime(),
                e.endsAt() == null ? null : e.endsAt().atZone(zone).toOffsetDateTime());
    }
}
