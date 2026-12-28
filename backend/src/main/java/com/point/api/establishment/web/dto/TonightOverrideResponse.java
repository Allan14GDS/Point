package com.point.api.establishment.web.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/** Exceção de horário da noite operacional atual (ex.: "Especial DJ Areia"), com prioridade sobre a grade. */
public record TonightOverrideResponse(LocalDate date, boolean closed, LocalTime openTime, LocalTime closeTime,
                                      boolean closesNextDay, String reason) {
}
