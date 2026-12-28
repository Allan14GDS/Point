package com.point.api.establishment.web.dto;

import java.time.LocalTime;

/** Linha da grade semanal. {@code dayOfWeek}: 0 = domingo ... 6 = sábado. Horários são relógio de parede do local. */
public record RegularHoursResponse(int dayOfWeek, boolean closed, LocalTime openTime, LocalTime closeTime,
                                   boolean closesNextDay) {
}
