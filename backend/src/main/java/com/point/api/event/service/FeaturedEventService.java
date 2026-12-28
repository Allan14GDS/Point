package com.point.api.event.service;

import com.point.api.event.domain.EventPromo;
import com.point.api.event.repository.EventPromoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Destaque de hoje/próximo evento para os cards da descoberta, em lote (1 consulta para a página inteira). */
@Service
public class FeaturedEventService {

    /** Só destaca o que acontece nos próximos dias (a agenda completa fica na página do point). */
    public static final Duration HORIZON = Duration.ofDays(7);

    private final EventPromoRepository eventRepository;

    public FeaturedEventService(EventPromoRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    /** Para cada local com evento vigente no horizonte: o que começa primeiro (em andamento ou próximo). */
    @Transactional(readOnly = true)
    public Map<UUID, FeaturedEvent> featuredFor(Collection<UUID> establishmentIds, Instant now) {
        if (establishmentIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, FeaturedEvent> result = new HashMap<>();
        for (EventPromo e : eventRepository.findFeaturedCandidates(
                establishmentIds, now, now.minus(EventPromo.OPEN_ENDED_DURATION), now.plus(HORIZON))) {
            // Ordenado por início: o primeiro de cada local é o destaque.
            result.putIfAbsent(e.getEstablishmentId(),
                    new FeaturedEvent(e.getId(), e.getTitle(), e.getType(), e.getStartsAt(), e.getEndsAt()));
        }
        return result;
    }
}
