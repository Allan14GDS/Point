package com.point.api.event.service;

import com.point.api.common.web.Pages;
import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.event.domain.AgendaWindow;
import com.point.api.event.domain.EventPromo;
import com.point.api.event.domain.EventRsvp;
import com.point.api.event.domain.EventType;
import com.point.api.event.domain.RsvpStatus;
import com.point.api.event.repository.EventPromoRepository;
import com.point.api.event.repository.EventRsvpRepository;
import com.point.api.event.repository.RsvpCount;
import com.point.api.event.web.dto.CityEventResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Agenda global da cidade ({@code GET /api/events}): eventos e promoções vigentes de estabelecimentos
 * ACTIVE/TRIAL, em ordem cronológica, com filtro por janela (hoje, amanhã, fim de semana) e tipo.
 *
 * <p>Sem N+1: 1 consulta de ids (filtro, ordem e paginação no banco) + 1 para os eventos + 1 para os locais +
 * 1 para as contagens de RSVP + 1 para o RSVP do usuário (só se logado), independente do tamanho da página.
 */
@Service
public class CityAgendaService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;

    private final EventPromoRepository eventRepository;
    private final EstablishmentRepository establishmentRepository;
    private final EventRsvpRepository rsvpRepository;
    private final Clock clock;

    public CityAgendaService(EventPromoRepository eventRepository, EstablishmentRepository establishmentRepository,
                             EventRsvpRepository rsvpRepository, Clock clock) {
        this.eventRepository = eventRepository;
        this.establishmentRepository = establishmentRepository;
        this.rsvpRepository = rsvpRepository;
        this.clock = clock;
    }

    /**
     * @param window  ALL (padrão), TODAY, TOMORROW ou WEEKEND (400 {@code INVALID_WINDOW})
     * @param type    EVENT, LINEUP ou PROMO (400 {@code INVALID_TYPE}); nulo/vazio = todos
     * @param userId  usuário logado (para {@code myRsvpStatus}) ou nulo para visitante
     */
    @Transactional(readOnly = true)
    public PageResponse<CityEventResponse> list(String window, String type, UUID userId, Integer page, Integer size) {
        AgendaWindow w = parseWindow(window);
        EventType t = parseType(type);
        int p = Pages.index(page);
        int s = size == null ? DEFAULT_PAGE_SIZE : Math.clamp(size, 1, MAX_PAGE_SIZE);
        Instant now = clock.instant();

        List<UUID> ids = eventRepository.findAgendaIds(now, now.minus(EventPromo.OPEN_ENDED_DURATION), w.name(),
                t == null ? null : t.name(), s + 1, (long) p * s);
        boolean hasNext = ids.size() > s;
        List<UUID> pageIds = hasNext ? ids.subList(0, s) : ids;
        if (pageIds.isEmpty()) {
            return new PageResponse<>(List.of(), p, s, false);
        }

        Map<UUID, EventPromo> events = eventRepository.findAllById(pageIds).stream()
                .collect(Collectors.toMap(EventPromo::getId, Function.identity()));
        Map<UUID, Establishment> places = establishmentRepository
                .findAllById(events.values().stream().map(EventPromo::getEstablishmentId).distinct().toList()).stream()
                .collect(Collectors.toMap(Establishment::getId, Function.identity()));

        Map<UUID, int[]> counts = new HashMap<>(); // [interessados, confirmados]
        for (RsvpCount c : rsvpRepository.countByEvents(pageIds)) {
            counts.computeIfAbsent(c.eventId(), k -> new int[2])[c.status() == RsvpStatus.INTERESTED ? 0 : 1] = (int) c.total();
        }
        Map<UUID, RsvpStatus> mine = userId == null ? Map.of()
                : rsvpRepository.findByUserIdAndEventIdIn(userId, pageIds).stream()
                .collect(Collectors.toMap(EventRsvp::getEventId, EventRsvp::getStatus, (a, b) -> a));

        List<CityEventResponse> items = pageIds.stream().map(events::get).map(e -> {
            Establishment place = places.get(e.getEstablishmentId());
            int[] c = counts.getOrDefault(e.getId(), new int[2]);
            return new CityEventResponse(e.getId(), e.getTitle(), e.getDescription(), e.getType(),
                    e.getStartsAt().atZone(place.getZoneId()).toOffsetDateTime(),
                    e.getEndsAt() == null ? null : e.getEndsAt().atZone(place.getZoneId()).toOffsetDateTime(),
                    e.getBannerUrl(), c[0], c[1], mine.get(e.getId()), place.getId(), place.getName(),
                    place.getCategory(), place.getNeighborhood(), place.getCity(), place.getZoneId().getId());
        }).toList();
        return new PageResponse<>(items, p, s, hasNext);
    }

    static AgendaWindow parseWindow(String raw) {
        if (raw == null || raw.isBlank()) {
            return AgendaWindow.ALL;
        }
        try {
            return AgendaWindow.valueOf(raw.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("INVALID_WINDOW", "Janela desconhecida: " + raw.strip());
        }
    }

    static EventType parseType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return EventType.valueOf(raw.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("INVALID_TYPE", "Tipo desconhecido: " + raw.strip());
        }
    }
}
