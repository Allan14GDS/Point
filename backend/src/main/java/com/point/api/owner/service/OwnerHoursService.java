package com.point.api.owner.service;

import com.point.api.common.web.Pages;
import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.EstablishmentHourOverride;
import com.point.api.establishment.domain.EstablishmentRegularHours;
import com.point.api.establishment.repository.HourOverrideRepository;
import com.point.api.establishment.repository.RegularHoursRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.web.dto.OperatingStatusResponse;
import com.point.api.establishment.web.dto.TonightOverrideResponse;
import com.point.api.owner.web.dto.OverrideRequest;
import com.point.api.owner.web.dto.OwnerHoursResponse;
import com.point.api.owner.web.dto.ReplaceHoursRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Grade semanal e exceções por data. As duas tabelas são lidas pelo {@code OperatingHoursService} a cada
 * consulta (sem cache), então qualquer alteração vale na hora para o chat, os check-ins e a página pública.
 * A regra {@code closes_next_day = (close <= open)} é derivada aqui, igual ao CHECK do banco.
 */
@Service
public class OwnerHoursService {

    public static final int DEFAULT_OVERRIDES_PAGE = 50;
    public static final int MAX_OVERRIDES_PAGE = 100;
    /** Até quanto no futuro se aceita uma exceção. */
    static final int MAX_DAYS_AHEAD = 366;

    private final OwnerAccess access;
    private final RegularHoursRepository regularHoursRepository;
    private final HourOverrideRepository overrideRepository;
    private final OperatingHoursService operatingHoursService;
    private final Clock clock;

    public OwnerHoursService(OwnerAccess access, RegularHoursRepository regularHoursRepository,
                             HourOverrideRepository overrideRepository, OperatingHoursService operatingHoursService,
                             Clock clock) {
        this.access = access;
        this.regularHoursRepository = regularHoursRepository;
        this.overrideRepository = overrideRepository;
        this.operatingHoursService = operatingHoursService;
        this.clock = clock;
    }

    /** Substitui a grade inteira (dia ausente = fechado). */
    @Transactional
    public OwnerHoursResponse replaceHours(UUID establishmentId, UUID ownerId, ReplaceHoursRequest request) {
        Establishment e = access.requireManageableForUpdate(establishmentId, ownerId);

        Set<Integer> seen = new HashSet<>();
        List<EstablishmentRegularHours> rows = new java.util.ArrayList<>();
        for (ReplaceHoursRequest.DayHours d : request.days()) {
            if (!seen.add(d.dayOfWeek())) {
                throw ApiException.badRequest("INVALID_HOURS", "Dia da semana repetido: " + d.dayOfWeek());
            }
            if (d.closed()) {
                rows.add(EstablishmentRegularHours.of(establishmentId, d.dayOfWeek(), null, null, true));
                continue;
            }
            requireTimes(d.openTime(), d.closeTime(), d.closesNextDay(), "dia " + d.dayOfWeek());
            rows.add(EstablishmentRegularHours.of(establishmentId, d.dayOfWeek(), d.openTime(), d.closeTime(), false));
        }

        regularHoursRepository.deleteAllFor(establishmentId); // bulk: executa antes dos inserts
        regularHoursRepository.saveAll(rows);
        regularHoursRepository.flush();

        Map<Integer, EstablishmentRegularHours> byDay = rows.stream()
                .collect(Collectors.toMap(h -> (int) h.getDayOfWeek(), h -> h));
        return new OwnerHoursResponse(OwnerEstablishmentService.week(byDay),
                OperatingStatusResponse.from(operatingHoursService.statusAt(e, clock.instant())));
    }

    /** Exceções da noite de ontem em diante (a de ontem ainda pode estar valendo na madrugada), em ordem de data. */
    @Transactional(readOnly = true)
    public PageResponse<TonightOverrideResponse> listOverrides(UUID establishmentId, UUID ownerId, Integer page,
                                                               Integer size) {
        Establishment e = access.requireOwned(establishmentId, ownerId);
        int p = Pages.index(page);
        int s = size == null ? DEFAULT_OVERRIDES_PAGE : Math.clamp(size, 1, MAX_OVERRIDES_PAGE);
        LocalDate from = today(e).minusDays(1);
        Slice<EstablishmentHourOverride> slice = overrideRepository.findByEstablishmentIdAndOverrideDateGreaterThanEqual(
                establishmentId, from, PageRequest.of(p, s, Sort.by("overrideDate")));
        return new PageResponse<>(slice.getContent().stream().map(OwnerHoursService::toResponse).toList(), p, s,
                slice.hasNext());
    }

    /** Cria ou atualiza a exceção da data (upsert atômico). Devolve também se já existia. */
    @Transactional
    public UpsertResult upsertOverride(UUID establishmentId, UUID ownerId, OverrideRequest r) {
        Establishment e = access.requireManageableForUpdate(establishmentId, ownerId);

        LocalDate today = today(e);
        if (r.date().isBefore(today.minusDays(1)) || r.date().isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw ApiException.badRequest("INVALID_DATE",
                    "A data da exceção deve estar entre ontem e %d dias à frente.".formatted(MAX_DAYS_AHEAD));
        }
        boolean closed = r.closed();
        LocalTime open = closed ? null : r.openTime();
        LocalTime close = closed ? null : r.closeTime();
        if (!closed) {
            requireTimes(open, close, null, "exceção");
        }
        String reason = r.reason() == null || r.reason().isBlank() ? null : r.reason().strip();
        boolean closesNextDay = !closed && !close.isAfter(open);

        boolean existed = overrideRepository.existsByEstablishmentIdAndOverrideDate(establishmentId, r.date());
        overrideRepository.upsert(UUID.randomUUID(), establishmentId, r.date(), open, close, closesNextDay, closed,
                reason, clock.instant().truncatedTo(ChronoUnit.MICROS));
        return new UpsertResult(new TonightOverrideResponse(r.date(), closed, open, close, closesNextDay, reason), existed);
    }

    /** Remove a exceção da data (idempotente). */
    @Transactional
    public void deleteOverride(UUID establishmentId, UUID ownerId, LocalDate date) {
        access.requireManageable(establishmentId, ownerId);
        overrideRepository.deleteByDate(establishmentId, date);
    }

    public record UpsertResult(TonightOverrideResponse override, boolean updated) {
    }

    private LocalDate today(Establishment e) {
        return clock.instant().atZone(e.getZoneId()).toLocalDate();
    }

    private static TonightOverrideResponse toResponse(EstablishmentHourOverride o) {
        return new TonightOverrideResponse(o.getOverrideDate(), o.isClosed(), o.getOpenTime(), o.getCloseTime(),
                o.isClosesNextDay(), o.getReason());
    }

    /** Horários obrigatórios e coerentes; {@code closesNextDay} enviado precisa bater com {@code close <= open}. */
    private static void requireTimes(LocalTime open, LocalTime close, Boolean closesNextDay, String where) {
        if (open == null || close == null) {
            throw ApiException.badRequest("INVALID_HOURS", "Informe abertura e fechamento (%s).".formatted(where));
        }
        boolean derived = !close.isAfter(open);
        if (closesNextDay != null && closesNextDay != derived) {
            throw ApiException.badRequest("INVALID_HOURS",
                    "closesNextDay=%s é incoerente com %s → %s (%s).".formatted(closesNextDay, open, close, where));
        }
    }
}
