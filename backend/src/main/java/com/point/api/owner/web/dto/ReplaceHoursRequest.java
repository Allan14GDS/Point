package com.point.api.owner.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.List;

/**
 * Substitui a grade semanal inteira: dia ausente = fechado. {@code closesNextDay} é opcional e, se enviado,
 * precisa ser coerente com os horários ({@code close <= open}); a resposta sempre traz o valor derivado.
 */
public record ReplaceHoursRequest(@NotNull @Size(max = 7) List<@Valid @NotNull DayHours> days) {

    public record DayHours(@NotNull @Min(0) @Max(6) Integer dayOfWeek, boolean closed, LocalTime openTime,
                           LocalTime closeTime, Boolean closesNextDay) {
    }
}
