package com.point.api.owner.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Exceção da noite que começa em {@code date} (data operacional, no fuso do local): fechada o dia todo
 * ({@code closed}) ou com horário especial ({@code openTime}/{@code closeTime}; fechar na madrugada = horário menor).
 */
public record OverrideRequest(@NotNull LocalDate date, boolean closed, LocalTime openTime, LocalTime closeTime,
                              @Size(max = 200) String reason) {
}
