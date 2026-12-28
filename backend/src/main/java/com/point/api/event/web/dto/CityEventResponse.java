package com.point.api.event.web.dto;

import com.point.api.event.domain.EventType;
import com.point.api.event.domain.RsvpStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Item da agenda da cidade: o evento (horários com o offset do fuso do local), um resumo do estabelecimento e os
 * contadores de RSVP.
 *
 * @param timezone     fuso IANA do estabelecimento (o frontend formata os horários nele)
 * @param myRsvpStatus RSVP do usuário autenticado, ou nulo (sem RSVP ou visitante)
 */
public record CityEventResponse(UUID id, String title, String description, EventType type, OffsetDateTime startsAt,
                                OffsetDateTime endsAt, String bannerUrl, int interestedCount, int confirmedCount,
                                RsvpStatus myRsvpStatus, UUID establishmentId, String establishmentName,
                                String establishmentCategory, String neighborhood, String city, String timezone) {
}
