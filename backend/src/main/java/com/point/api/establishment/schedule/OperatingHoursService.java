package com.point.api.establishment.schedule;

import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.EstablishmentHourOverride;
import com.point.api.establishment.domain.EstablishmentRegularHours;
import com.point.api.establishment.repository.HourOverrideRepository;
import com.point.api.establishment.repository.RegularHoursRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Carrega horário padrão + exceções do banco e delega a decisão ao {@link OperatingHoursCalculator}.
 * Fonte única da verdade para "está aberto?" — o chat e qualquer outro módulo devem passar por aqui.
 */
@Service
public class OperatingHoursService {

    private final RegularHoursRepository regularHoursRepository;
    private final HourOverrideRepository hourOverrideRepository;

    public OperatingHoursService(RegularHoursRepository regularHoursRepository,
                                 HourOverrideRepository hourOverrideRepository) {
        this.regularHoursRepository = regularHoursRepository;
        this.hourOverrideRepository = hourOverrideRepository;
    }

    @Transactional(readOnly = true)
    public OperatingStatus statusAt(Establishment establishment, Instant now) {
        ZoneId zone = establishment.getZoneId();
        LocalDate today = now.atZone(zone).toLocalDate();
        List<EstablishmentRegularHours> regular = regularHoursRepository.findByEstablishmentId(establishment.getId());
        List<EstablishmentHourOverride> overrides = hourOverrideRepository
                .findByEstablishmentIdAndOverrideDateBetween(establishment.getId(), today.minusDays(1),
                        today.plusDays(OperatingHoursCalculator.LOOKAHEAD_DAYS));
        return compute(establishment, now, regular, overrides);
    }

    /**
     * Status de vários locais com 2 consultas no total (horários padrão + exceções), independentemente
     * do tamanho da lista. Resultado indexado pelo id do estabelecimento.
     */
    @Transactional(readOnly = true)
    public Map<UUID, OperatingStatus> statusesAt(Collection<Establishment> establishments, Instant now) {
        if (establishments.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = establishments.stream().map(Establishment::getId).toList();
        // Janela única que cobre qualquer fuso (UTC-12..UTC+14): a noite de ontem até o horizonte de abertura.
        LocalDate utcToday = now.atZone(ZoneOffset.UTC).toLocalDate();

        Map<UUID, List<EstablishmentRegularHours>> regularById = regularHoursRepository
                .findByEstablishmentIdIn(ids).stream()
                .collect(Collectors.groupingBy(EstablishmentRegularHours::getEstablishmentId));
        Map<UUID, List<EstablishmentHourOverride>> overridesById = hourOverrideRepository
                .findByEstablishmentIdInAndOverrideDateBetween(ids, utcToday.minusDays(2),
                        utcToday.plusDays(OperatingHoursCalculator.LOOKAHEAD_DAYS + 2))
                .stream()
                .collect(Collectors.groupingBy(EstablishmentHourOverride::getEstablishmentId));

        Map<UUID, OperatingStatus> result = new HashMap<>();
        for (Establishment e : establishments) {
            result.put(e.getId(), compute(e, now,
                    regularById.getOrDefault(e.getId(), List.of()),
                    overridesById.getOrDefault(e.getId(), List.of())));
        }
        return result;
    }

    private static OperatingStatus compute(Establishment establishment, Instant now,
                                           List<EstablishmentRegularHours> regular,
                                           List<EstablishmentHourOverride> overrides) {
        ZoneId zone = establishment.getZoneId();

        Map<Short, DailySchedule> regularByDay = regular.stream()
                .collect(Collectors.toMap(EstablishmentRegularHours::getDayOfWeek,
                        EstablishmentRegularHours::toDailySchedule));
        Map<LocalDate, DailySchedule> overridesByDate = overrides.stream()
                .collect(Collectors.toMap(EstablishmentHourOverride::getOverrideDate,
                        EstablishmentHourOverride::toDailySchedule));

        Function<LocalDate, DailySchedule> scheduleForDate = date -> {
            DailySchedule override = overridesByDate.get(date); // exceção da data tem prioridade
            if (override != null) {
                return override;
            }
            return regularByDay.getOrDefault(
                    EstablishmentRegularHours.toDbDayOfWeek(date.getDayOfWeek()),
                    DailySchedule.notConfigured());
        };

        return OperatingHoursCalculator.statusAt(now, zone, scheduleForDate);
    }
}
