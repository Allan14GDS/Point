package com.point.api.establishment.service;

import com.point.api.common.web.Pages;
import com.point.api.checkin.service.CheckinStats;
import com.point.api.checkin.service.CheckinStatsService;
import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.EstablishmentCategory;
import com.point.api.establishment.domain.EstablishmentHourOverride;
import com.point.api.establishment.domain.EstablishmentRegularHours;
import com.point.api.establishment.domain.SubscriptionStatus;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.repository.EstablishmentSpecifications;
import com.point.api.establishment.repository.HourOverrideRepository;
import com.point.api.establishment.repository.RegularHoursRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.event.service.FeaturedEvent;
import com.point.api.event.service.FeaturedEventService;
import com.point.api.establishment.web.dto.EstablishmentDetailResponse;
import com.point.api.establishment.web.dto.EstablishmentSummaryResponse;
import com.point.api.establishment.web.dto.FeaturedEventResponse;
import com.point.api.establishment.web.dto.OperatingStatusResponse;
import com.point.api.establishment.web.dto.RegularHoursResponse;
import com.point.api.establishment.web.dto.TonightOverrideResponse;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Descoberta ("O que temos pra hoje?") e página do point.
 *
 * <p>Listagem: filtros de banco (assinatura, {@code category}, {@code q},
 * {@code city}, {@code state}) → status e check-ins da noite em
 * lote (4 consultas, independentemente do tamanho) → filtro {@code openNow} → ordenação
 * <b>abertos agora, mais check-ins na noite, nome</b> → paginação. Como o aberto/fechado e a noite
 * operacional dependem do fuso e das exceções de cada local, a ordenação é feita em memória sobre os
 * candidatos filtrados (adequado para uma cidade/região). Em escala nacional, materializar o status
 * (ex.: tabela/cache atualizado por job) e ordenar no banco.
 */
@Service
public class EstablishmentQueryService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;
    public static final int MAX_QUERY_LENGTH = 80;
    public static final int MAX_CITY_LENGTH = 100;

    /** Assinaturas que aparecem na descoberta. PAST_DUE e CANCELED ficam fora. */
    static final Set<SubscriptionStatus> LISTED = EnumSet.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.TRIAL);

    private final EstablishmentRepository establishmentRepository;
    private final OperatingHoursService operatingHoursService;
    private final CheckinStatsService checkinStatsService;
    private final FeaturedEventService featuredEventService;
    private final RegularHoursRepository regularHoursRepository;
    private final HourOverrideRepository hourOverrideRepository;
    private final Clock clock;

    public EstablishmentQueryService(EstablishmentRepository establishmentRepository,
                                     OperatingHoursService operatingHoursService,
                                     CheckinStatsService checkinStatsService,
                                     FeaturedEventService featuredEventService,
                                     RegularHoursRepository regularHoursRepository,
                                     HourOverrideRepository hourOverrideRepository,
                                     Clock clock) {
        this.establishmentRepository = establishmentRepository;
        this.operatingHoursService = operatingHoursService;
        this.checkinStatsService = checkinStatsService;
        this.featuredEventService = featuredEventService;
        this.regularHoursRepository = regularHoursRepository;
        this.hourOverrideRepository = hourOverrideRepository;
        this.clock = clock;
    }

    /**
     * @param q       trecho do nome, bairro ou cidade (opcional)
     * @param category categoria exata (opcional; 400 INVALID_CATEGORY se desconhecida)
     * @param openNow  true = só os abertos agora
     * @param city     nome exato da cidade, sem diferenciar caixa, acentos ou espaços (opcional)
     * @param state    UF de 2 letras (opcional; sem ela, a cidade vale em qualquer estado)
     * @param userId   usuário logado (para o estado de check-in) ou nulo para visitante
     */
    @Transactional(readOnly = true)
    public PageResponse<EstablishmentSummaryResponse> list(String q, String category, Boolean openNow,
                                                           String city, String state,
                                                           Integer page, Integer size, UUID userId) {
        int p = Pages.index(page);
        int s = size == null ? DEFAULT_PAGE_SIZE : Math.clamp(size, 1, MAX_PAGE_SIZE);
        Instant now = clock.instant();

        Specification<Establishment> spec = EstablishmentSpecifications.subscriptionIn(LISTED);
        if (category != null && !category.isBlank()) {
            spec = spec.and(EstablishmentSpecifications.category(parseCategory(category)));
        }
        if (q != null && !q.isBlank()) {
            if (q.strip().length() > MAX_QUERY_LENGTH) {
                throw ApiException.badRequest("INVALID_QUERY", "A busca deve ter no máximo %d caracteres.".formatted(MAX_QUERY_LENGTH));
            }
            spec = spec.and(EstablishmentSpecifications.textMatches(q));
        }
        if (city != null && !city.isBlank()) {
            if (city.strip().length() > MAX_CITY_LENGTH) {
                throw ApiException.badRequest("INVALID_CITY", "A cidade deve ter no máximo %d caracteres.".formatted(MAX_CITY_LENGTH));
            }
            spec = spec.and(EstablishmentSpecifications.cityEquals(city));
        }
        if (state != null && !state.isBlank()) {
            if (!state.strip().matches("[A-Za-z]{2}")) {
                throw ApiException.badRequest("INVALID_STATE", "O estado deve ser a sigla com 2 letras.");
            }
            spec = spec.and(EstablishmentSpecifications.state(state.strip()));
        }
        // Ordem estável de base (nome, id); o resto é desempatado pelo comparador abaixo.
        List<Establishment> candidates = establishmentRepository.findAll(spec, Sort.by("name").and(Sort.by("id")));

        // Horários, exceções e check-ins de TODOS os candidatos em lote (sem N+1).
        Map<UUID, OperatingStatus> statuses = operatingHoursService.statusesAt(candidates, now);
        Map<UUID, LocalDate> nights = new HashMap<>();
        statuses.forEach((id, st) -> nights.put(id, st.operationalDate()));
        Map<UUID, CheckinStats> stats = checkinStatsService.statsFor(nights, userId);

        Function<Establishment, CheckinStats> statsOf = e -> stats.getOrDefault(e.getId(), CheckinStats.NONE);
        Comparator<Establishment> ranking = Comparator
                .comparing((Establishment e) -> !statuses.get(e.getId()).open())       // abertos primeiro
                .thenComparing(e -> -statsOf.apply(e).count())                           // mais movimento
                .thenComparing(e -> e.getName().toLowerCase(Locale.ROOT))                // nome A-Z
                .thenComparing(Establishment::getId);

        List<Establishment> ranked = candidates.stream()
                .filter(e -> !Boolean.TRUE.equals(openNow) || statuses.get(e.getId()).open())
                .sorted(ranking)
                .toList();

        int from = (int) Math.min((long) p * s, ranked.size());
        int to = Math.min(from + s, ranked.size());
        List<Establishment> pageItems = ranked.subList(from, to);
        // Destaque de evento só para os itens da página (1 consulta em lote).
        Map<UUID, FeaturedEvent> featured = featuredEventService
                .featuredFor(pageItems.stream().map(Establishment::getId).toList(), now);
        List<EstablishmentSummaryResponse> items = pageItems.stream()
                .map(e -> EstablishmentSummaryResponse.from(e,
                        OperatingStatusResponse.from(statuses.get(e.getId())), statsOf.apply(e),
                        featured.containsKey(e.getId())
                                ? FeaturedEventResponse.from(featured.get(e.getId()), e.getZoneId()) : null))
                .toList();
        return new PageResponse<>(items, p, s, to < ranked.size());
    }

    @Transactional(readOnly = true)
    public EstablishmentDetailResponse get(UUID id, UUID userId) {
        Establishment establishment = establishmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("ESTABLISHMENT_NOT_FOUND", "Estabelecimento não encontrado."));
        if (!establishment.getSubscriptionStatus().isServiceable()) {
            throw ApiException.subscriptionInactive();
        }
        OperatingStatus status = operatingHoursService.statusAt(establishment, clock.instant());
        LocalDate night = status.operationalDate();
        CheckinStats stats = checkinStatsService.statsFor(Map.of(id, night), userId).getOrDefault(id, CheckinStats.NONE);

        Map<Integer, EstablishmentRegularHours> byDay = regularHoursRepository.findByEstablishmentId(id).stream()
                .collect(Collectors.toMap(h -> (int) h.getDayOfWeek(), Function.identity()));
        List<RegularHoursResponse> week = java.util.stream.IntStream.range(0, 7)
                .mapToObj(dow -> weekRow(dow, byDay.get(dow))).toList();

        // Aberto: a exceção que vale é a da sessão em andamento (pode ter aberto depois da meia-noite).
        LocalDate scheduleDate = status.open() ? status.currentWindow().operationalDate() : night;
        TonightOverrideResponse override = hourOverrideRepository
                .findByEstablishmentIdAndOverrideDateBetween(id, scheduleDate, scheduleDate).stream().findFirst()
                .map(EstablishmentQueryService::toResponse).orElse(null);

        return EstablishmentDetailResponse.from(establishment, OperatingStatusResponse.from(status), stats, week, override);
    }

    private static RegularHoursResponse weekRow(int dayOfWeek, EstablishmentRegularHours h) {
        // Sem linha para o dia = fechado (mesma regra do cálculo de ABERTO/FECHADO).
        if (h == null || h.isClosed()) {
            return new RegularHoursResponse(dayOfWeek, true, null, null, false);
        }
        return new RegularHoursResponse(dayOfWeek, false, h.getOpenTime(), h.getCloseTime(), h.isClosesNextDay());
    }

    private static TonightOverrideResponse toResponse(EstablishmentHourOverride o) {
        return new TonightOverrideResponse(o.getOverrideDate(), o.isClosed(),
                o.isClosed() ? null : o.getOpenTime(), o.isClosed() ? null : o.getCloseTime(),
                !o.isClosed() && o.isClosesNextDay(), o.getReason());
    }

    private static String parseCategory(String raw) {
        try {
            return EstablishmentCategory.valueOf(raw.strip().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_CATEGORY", "Categoria desconhecida: " + raw.strip());
        }
    }
}
