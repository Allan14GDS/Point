package com.point.api.establishment.schedule;

import java.time.LocalDate;

/**
 * Status calculado de um estabelecimento num instante.
 *
 * @param open             se está aberto (e, portanto, se o chat aceita mensagens)
 * @param operationalDate  noite operacional a que o instante pertence (sala do chat); depende só do relógio
 *                         (corte às 06:00), não da janela em andamento
 * @param currentWindow    janela em andamento, quando aberto; {@code null} se fechado
 * @param nextWindow       próxima abertura conhecida (até {@link OperatingHoursCalculator#LOOKAHEAD_DAYS} dias);
 *                         {@code null} se aberto ou se não há abertura no horizonte
 */
public record OperatingStatus(
        boolean open,
        LocalDate operationalDate,
        OperatingWindow currentWindow,
        OperatingWindow nextWindow) {

    public static OperatingStatus openIn(OperatingWindow window, LocalDate operationalDate) {
        return new OperatingStatus(true, operationalDate, window, null);
    }

    public static OperatingStatus closed(LocalDate operationalDate, OperatingWindow next) {
        return new OperatingStatus(false, operationalDate, null, next);
    }
}
