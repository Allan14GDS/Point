package com.point.api.owner.web.dto;

import com.point.api.event.domain.EventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** {@code startsAt}/{@code endsAt} são horário de parede no fuso do estabelecimento (ex.: "2026-12-20T22:00"). */
public record CreateEventRequest(@NotBlank @Size(max = 140) String title, @Size(max = 2000) String description,
                                 @NotNull EventType type, @NotNull LocalDateTime startsAt, LocalDateTime endsAt,
                                 @Size(max = 500) String bannerUrl) {
}
