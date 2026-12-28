package com.point.api.event.service;

import com.point.api.event.domain.EventType;

import java.time.Instant;
import java.util.UUID;

/** Evento/promo em destaque de um local (o primeiro vigente dos próximos dias). */
public record FeaturedEvent(UUID id, String title, EventType type, Instant startsAt, Instant endsAt) {
}
