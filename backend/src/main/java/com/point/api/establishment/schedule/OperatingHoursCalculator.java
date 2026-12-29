package com.point.api.establishment.schedule;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.function.Function;

/**
 * Regra de ABERTO/FECHADO — pura e determinística (sem I/O, sem relógio do sistema).
 *
 * <p>Algoritmo, para um instante {@code now} no fuso do estabelecimento:
 * <ol>
 *   <li>Seja {@code hoje} a data local de {@code now}. Uma janela que começou ontem pode atravessar a
 *       madrugada, então as candidatas são as noites de <b>ontem</b> e de <b>hoje</b> (nessa ordem:
 *       uma sessão em andamento tem prioridade).</li>
 *   <li>Para cada noite {@code D}, o horário efetivo vem de {@code scheduleForDate(D)}, que já deve
 *       priorizar a exceção da data sobre o horário padrão do dia da semana.</li>
 *   <li>Se {@code now} cai em {@code [abertura, fechamento)} de alguma janela: ABERTO.</li>
 *   <li>Caso contrário: FECHADO, e procura-se a próxima abertura.</li>
 * </ol>
 *
 * <p>A data operacional tem uma única regra, aberto ou fechado: a virada é em {@link #OPERATIONAL_DAY_CUTOFF}
 * (00:00–05:59 pertence à noite anterior). Assim ela nunca volta atrás quando o local fecha, inclusive em
 * sessões que começam depois da meia-noite e em locais 24h. Uma sessão que passa das 06:00 muda de noite às 06:00.
 *
 * <p>Exemplo: sexta com padrão 22:00→02:00 e exceção "DJ Areia" 22:00→05:00. Sábado 04:30 → a noite
 * de sexta é resolvida pela exceção, então está ABERTO com data operacional = sexta.
 */
public final class OperatingHoursCalculator {

    /** Horário em que uma noite operacional termina para fins de data (check-ins, sala do chat). */
    public static final LocalTime OPERATIONAL_DAY_CUTOFF = LocalTime.of(6, 0);

    /** Horizonte de busca da próxima abertura. */
    public static final int LOOKAHEAD_DAYS = 7;

    private OperatingHoursCalculator() {
    }

    public static OperatingStatus statusAt(Instant now, ZoneId zone, Function<LocalDate, DailySchedule> scheduleForDate) {
        LocalDate today = now.atZone(zone).toLocalDate();

        for (LocalDate night : new LocalDate[] {today.minusDays(1), today}) {
            Optional<OperatingWindow> window = scheduleForDate.apply(night).windowFor(night, zone);
            if (window.isPresent() && window.get().contains(now)) {
                return OperatingStatus.openIn(window.get(), operationalDateOf(now, zone));
            }
        }

        return OperatingStatus.closed(operationalDateOf(now, zone), nextOpening(now, zone, today, scheduleForDate));
    }

    /** Data operacional de um instante: entre 00:00 e o corte, ainda é a noite anterior. */
    public static LocalDate operationalDateOf(Instant instant, ZoneId zone) {
        ZonedDateTime local = instant.atZone(zone);
        return local.toLocalTime().isBefore(OPERATIONAL_DAY_CUTOFF)
                ? local.toLocalDate().minusDays(1)
                : local.toLocalDate();
    }

    private static OperatingWindow nextOpening(Instant now, ZoneId zone, LocalDate today,
                                               Function<LocalDate, DailySchedule> scheduleForDate) {
        for (int i = 0; i <= LOOKAHEAD_DAYS; i++) {
            LocalDate night = today.plusDays(i);
            Optional<OperatingWindow> window = scheduleForDate.apply(night).windowFor(night, zone);
            if (window.isPresent() && window.get().opensAt().toInstant().isAfter(now)) {
                return window.get();
            }
        }
        return null;
    }
}
