package com.point.api.establishment.schedule;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;

/**
 * Período concreto em que o estabelecimento está aberto. {@code operationalDate} é a data da grade/exceção que
 * originou a janela (a data em que ela abre); a noite operacional de um instante está em {@link OperatingStatus}.
 * Intervalo semiaberto: {@code [opensAt, closesAt)} — no instante exato do fechamento já está fechado.
 */
public record OperatingWindow(
        LocalDate operationalDate,
        ZonedDateTime opensAt,
        ZonedDateTime closesAt,
        ScheduleSource source,
        String reason) {

    public boolean contains(Instant instant) {
        return !instant.isBefore(opensAt.toInstant()) && instant.isBefore(closesAt.toInstant());
    }
}
