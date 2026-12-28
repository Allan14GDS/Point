package com.point.api.establishment.schedule;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Horário efetivo de uma data operacional (a "noite"), já resolvido entre exceção e horário padrão.
 *
 * <p>Uma janela que começa em {@code D} às {@code openTime} termina em {@code D} (ou {@code D+1} se
 * {@code closesNextDay}) às {@code closeTime}. {@code closesNextDay} precisa ser coerente com os
 * horários: é verdadeiro exatamente quando {@code closeTime <= openTime} (mesma regra da constraint
 * no banco). {@code openTime == closeTime} com {@code closesNextDay} representa 24h.
 */
public record DailySchedule(
        LocalTime openTime,
        LocalTime closeTime,
        boolean closesNextDay,
        boolean closed,
        ScheduleSource source,
        String reason) {

    public DailySchedule {
        Objects.requireNonNull(source, "source");
        if (!closed) {
            Objects.requireNonNull(openTime, "openTime");
            Objects.requireNonNull(closeTime, "closeTime");
            boolean crossesMidnight = !closeTime.isAfter(openTime);
            if (crossesMidnight != closesNextDay) {
                throw new IllegalArgumentException(
                        "closesNextDay=%s é incoerente com %s -> %s".formatted(closesNextDay, openTime, closeTime));
            }
        }
    }

    public static DailySchedule open(LocalTime openTime, LocalTime closeTime, ScheduleSource source, String reason) {
        return new DailySchedule(openTime, closeTime, !closeTime.isAfter(openTime), false, source, reason);
    }

    public static DailySchedule closed(ScheduleSource source, String reason) {
        return new DailySchedule(null, null, false, true, source, reason);
    }

    /** Sem linha de horário padrão nem exceção para a data: fechado. */
    public static DailySchedule notConfigured() {
        return closed(ScheduleSource.NONE, null);
    }

    /** Janela concreta (com fuso) iniciada na data operacional informada, se o local abre nela. */
    public Optional<OperatingWindow> windowFor(LocalDate operationalDate, ZoneId zone) {
        if (closed) {
            return Optional.empty();
        }
        // ZonedDateTime.of ajusta horários inexistentes/ambíguos em transições de horário de verão.
        ZonedDateTime opensAt = ZonedDateTime.of(operationalDate, openTime, zone);
        LocalDate closeDate = closesNextDay ? operationalDate.plusDays(1) : operationalDate;
        ZonedDateTime closesAt = ZonedDateTime.of(closeDate, closeTime, zone);
        return Optional.of(new OperatingWindow(operationalDate, opensAt, closesAt, source, reason));
    }
}
