package com.point.api.owner.service;

import com.point.api.common.web.Pages;
import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.event.domain.EventPromo;
import com.point.api.event.repository.EventPromoRepository;
import com.point.api.event.service.EventService;
import com.point.api.event.web.dto.EventResponse;
import com.point.api.owner.web.dto.CreateEventRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Cadastro e remoção de eventos/promos pelo dono. Horários chegam no relógio de parede do fuso do local. */
@Service
public class OwnerEventService {

    /** Até quanto no futuro se aceita agendar. */
    static final Duration MAX_AHEAD = Duration.ofDays(366);

    private final OwnerAccess access;
    private final EventPromoRepository eventRepository;
    private final EventService eventService;
    private final Clock clock;

    public OwnerEventService(OwnerAccess access, EventPromoRepository eventRepository, EventService eventService,
                             Clock clock) {
        this.access = access;
        this.eventRepository = eventRepository;
        this.eventService = eventService;
        this.clock = clock;
    }

    /** Vigentes e futuros (leitura permitida mesmo com assinatura inativa, para o dono ver o que tem cadastrado). */
    @Transactional(readOnly = true)
    public PageResponse<EventResponse> list(UUID establishmentId, UUID ownerId, Integer page, Integer size) {
        Establishment e = access.requireOwned(establishmentId, ownerId);
        int p = Pages.index(page);
        int s = size == null ? 20 : Math.clamp(size, 1, 50);
        Instant now = clock.instant();
        Slice<EventPromo> slice = eventRepository.findCurrent(establishmentId, now,
                now.minus(EventPromo.OPEN_ENDED_DURATION), PageRequest.of(p, s));
        return new PageResponse<>(eventService.describe(slice.getContent(), e.getZoneId(), ownerId), p, s, slice.hasNext());
    }

    @Transactional
    public EventResponse create(UUID establishmentId, UUID ownerId, CreateEventRequest r) {
        Establishment e = access.requireManageable(establishmentId, ownerId);
        Instant now = clock.instant();

        Instant starts = r.startsAt().atZone(e.getZoneId()).toInstant();
        Instant ends = r.endsAt() == null ? null : r.endsAt().atZone(e.getZoneId()).toInstant();
        if (ends != null && !ends.isAfter(starts)) {
            throw ApiException.badRequest("INVALID_PERIOD", "O término deve ser depois do início.");
        }
        Instant effectiveEnd = ends != null ? ends : starts.plus(EventPromo.OPEN_ENDED_DURATION);
        if (!effectiveEnd.isAfter(now)) {
            throw ApiException.badRequest("EVENT_IN_PAST", "Esse evento já terminou: escolha uma data futura.");
        }
        if (starts.isAfter(now.plus(MAX_AHEAD)) || (ends != null && ends.isAfter(now.plus(MAX_AHEAD)))) {
            throw ApiException.badRequest("INVALID_PERIOD", "Agende com no máximo 1 ano de antecedência.");
        }

        String description = r.description() == null || r.description().isBlank() ? null : r.description().strip();
        EventPromo saved = eventRepository.saveAndFlush(EventPromo.create(establishmentId, r.title().strip(),
                description, r.type(), starts, ends, parseUrl(r.bannerUrl())));
        return eventService.describe(List.of(saved), e.getZoneId(), ownerId).getFirst();
    }

    /** Remove o evento do próprio local (RSVPs saem junto, por ON DELETE CASCADE). Outro local → 404. */
    @Transactional
    public void delete(UUID establishmentId, UUID ownerId, UUID eventId) {
        access.requireManageable(establishmentId, ownerId);
        EventPromo event = eventRepository.findByIdAndEstablishmentId(eventId, establishmentId)
                .orElseThrow(() -> ApiException.notFound("EVENT_NOT_FOUND", "Evento não encontrado."));
        eventRepository.delete(event);
    }

    private static String parseUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String url = raw.strip();
        try {
            URI uri = URI.create(url);
            if (("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) && uri.getHost() != null) {
                return url;
            }
        } catch (IllegalArgumentException ignored) {
            // cai no erro abaixo
        }
        throw ApiException.badRequest("INVALID_URL", "O link do banner deve começar com http:// ou https://.");
    }
}
