package com.point.api.event.service;

import com.point.api.common.web.Pages;
import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.event.domain.EventPromo;
import com.point.api.event.domain.EventRsvp;
import com.point.api.event.domain.RsvpStatus;
import com.point.api.event.repository.EventPromoRepository;
import com.point.api.event.repository.EventRsvpRepository;
import com.point.api.event.repository.RsvpCount;
import com.point.api.event.web.dto.EventResponse;
import com.point.api.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Agenda do point (eventos, line-ups e promoções) e RSVP.
 *
 * <ul>
 *   <li>Tudo exige assinatura ACTIVE/TRIAL (403 {@code SUBSCRIPTION_INACTIVE}).</li>
 *   <li>Listagem: só o que ainda não terminou, em ordem cronológica, paginada, com contadores e o RSVP do usuário
 *       (contagem e RSVP em lote: 3 consultas por página, sem N+1).</li>
 *   <li>RSVP: o evento precisa pertencer ao estabelecimento da URL (404 {@code EVENT_NOT_FOUND}) e não ter
 *       terminado (409 {@code EVENT_ENDED}). Um por usuário/evento: trocar o status sobrescreve, repetir é
 *       idempotente; concorrência resolvida por upsert atômico no banco.</li>
 * </ul>
 */
@Service
public class EventService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;

    private final EstablishmentRepository establishmentRepository;
    private final EventPromoRepository eventRepository;
    private final EventRsvpRepository rsvpRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public EventService(EstablishmentRepository establishmentRepository, EventPromoRepository eventRepository,
                        EventRsvpRepository rsvpRepository, UserRepository userRepository, Clock clock) {
        this.establishmentRepository = establishmentRepository;
        this.eventRepository = eventRepository;
        this.rsvpRepository = rsvpRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /** @param userId usuário logado (para {@code myRsvpStatus}) ou nulo para visitante */
    @Transactional(readOnly = true)
    public PageResponse<EventResponse> list(UUID establishmentId, UUID userId, Integer page, Integer size) {
        Establishment establishment = findServiceable(establishmentId);
        int p = Pages.index(page);
        int s = size == null ? DEFAULT_PAGE_SIZE : Math.clamp(size, 1, MAX_PAGE_SIZE);
        Instant now = clock.instant();

        Slice<EventPromo> slice = eventRepository.findCurrent(establishmentId, now,
                now.minus(EventPromo.OPEN_ENDED_DURATION), PageRequest.of(p, s));
        return new PageResponse<>(toResponses(slice.getContent(), establishment.getZoneId(), userId), p, s, slice.hasNext());
    }

    @Transactional
    public EventResponse rsvp(UUID establishmentId, UUID eventId, UUID userId, RsvpStatus status) {
        Establishment establishment = findServiceable(establishmentId);
        EventPromo event = findEvent(establishmentId, eventId);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (!event.isCurrent(now)) {
            throw new ApiException(HttpStatus.CONFLICT, "EVENT_ENDED", "Este evento já terminou.");
        }
        if (!userRepository.existsById(userId)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "Usuário do token não encontrado.");
        }
        rsvpRepository.upsert(UUID.randomUUID(), eventId, userId, status.name(), now);
        return toResponses(List.of(event), establishment.getZoneId(), userId).getFirst();
    }

    /** Remove o RSVP (idempotente: sem RSVP, nada acontece). Permitido também após o fim do evento. */
    @Transactional
    public EventResponse removeRsvp(UUID establishmentId, UUID eventId, UUID userId) {
        Establishment establishment = findServiceable(establishmentId);
        EventPromo event = findEvent(establishmentId, eventId);
        rsvpRepository.deleteRsvp(eventId, userId);
        return toResponses(List.of(event), establishment.getZoneId(), userId).getFirst();
    }

    /** Monta as respostas (contadores em lote e RSVP de {@code userId}); também usado pelo painel do dono. */
    public List<EventResponse> describe(List<EventPromo> events, ZoneId zone, UUID userId) {
        return toResponses(events, zone, userId);
    }

    private List<EventResponse> toResponses(List<EventPromo> events, ZoneId zone, UUID userId) {
        if (events.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = events.stream().map(EventPromo::getId).toList();
        Map<UUID, int[]> counts = new HashMap<>(); // [interessados, confirmados]
        for (RsvpCount c : rsvpRepository.countByEvents(ids)) {
            int[] pair = counts.computeIfAbsent(c.eventId(), k -> new int[2]);
            pair[c.status() == RsvpStatus.INTERESTED ? 0 : 1] = (int) c.total();
        }
        Map<UUID, RsvpStatus> mine = userId == null ? Map.of()
                : rsvpRepository.findByUserIdAndEventIdIn(userId, ids).stream()
                .collect(Collectors.toMap(EventRsvp::getEventId, EventRsvp::getStatus, (a, b) -> a));

        return events.stream().map(e -> {
            int[] c = counts.getOrDefault(e.getId(), new int[2]);
            return new EventResponse(e.getId(), e.getTitle(), e.getDescription(), e.getType(),
                    e.getStartsAt().atZone(zone).toOffsetDateTime(),
                    e.getEndsAt() == null ? null : e.getEndsAt().atZone(zone).toOffsetDateTime(),
                    e.getBannerUrl(), c[0], c[1], mine.get(e.getId()));
        }).toList();
    }

    private Establishment findServiceable(UUID establishmentId) {
        Establishment establishment = establishmentRepository.findById(establishmentId)
                .orElseThrow(() -> ApiException.notFound("ESTABLISHMENT_NOT_FOUND", "Estabelecimento não encontrado."));
        if (!establishment.getSubscriptionStatus().isServiceable()) {
            throw ApiException.subscriptionInactive();
        }
        return establishment;
    }

    /** O evento precisa ser do estabelecimento da URL; de outro local, é como se não existisse. */
    private EventPromo findEvent(UUID establishmentId, UUID eventId) {
        return eventRepository.findByIdAndEstablishmentId(eventId, establishmentId)
                .orElseThrow(() -> ApiException.notFound("EVENT_NOT_FOUND", "Evento não encontrado."));
    }
}
