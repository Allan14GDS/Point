package com.point.api.event.web.dto;

import com.point.api.event.domain.EventType;
import com.point.api.event.domain.RsvpStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Evento/promo com os contadores de RSVP. Horários com o offset do fuso do estabelecimento.
 *
 * @param myRsvpStatus RSVP do usuário autenticado, ou nulo (sem RSVP ou visitante)
 */
public record EventResponse(UUID id, String title, String description, EventType type, OffsetDateTime startsAt,
                            OffsetDateTime endsAt, String bannerUrl, int interestedCount, int confirmedCount,
                            RsvpStatus myRsvpStatus) {
}
