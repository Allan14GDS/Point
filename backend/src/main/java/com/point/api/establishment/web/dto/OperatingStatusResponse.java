package com.point.api.establishment.web.dto;

import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.establishment.schedule.OperatingWindow;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Status de funcionamento (e, portanto, do chat). Horários no fuso do estabelecimento (com offset).
 *
 * @param opensAt      início da sessão atual (aberto) — nulo se fechado
 * @param closesAt     fechamento da sessão atual (aberto) — nulo se fechado
 * @param nextOpensAt  próxima abertura (fechado) — nulo se aberto ou sem horário nos próximos dias
 * @param source       REGULAR | OVERRIDE | NONE para a sessão atual/próxima
 * @param reason       motivo da exceção, ex.: "Especial DJ Areia"
 */
public record OperatingStatusResponse(
        boolean open,
        LocalDate operationalDate,
        OffsetDateTime opensAt,
        OffsetDateTime closesAt,
        OffsetDateTime nextOpensAt,
        OffsetDateTime nextClosesAt,
        String source,
        String reason) {

    public static OperatingStatusResponse from(OperatingStatus status) {
        OperatingWindow current = status.currentWindow();
        OperatingWindow next = status.nextWindow();
        OperatingWindow relevant = current != null ? current : next;
        return new OperatingStatusResponse(
                status.open(),
                status.operationalDate(),
                current == null ? null : current.opensAt().toOffsetDateTime(),
                current == null ? null : current.closesAt().toOffsetDateTime(),
                next == null ? null : next.opensAt().toOffsetDateTime(),
                next == null ? null : next.closesAt().toOffsetDateTime(),
                relevant == null ? null : relevant.source().name(),
                relevant == null ? null : relevant.reason());
    }
}
