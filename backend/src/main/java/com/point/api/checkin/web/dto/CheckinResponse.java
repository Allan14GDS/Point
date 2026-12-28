package com.point.api.checkin.web.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Check-in recém-criado + contagem atualizada da noite. */
public record CheckinResponse(UUID id, LocalDate operationalDate, boolean anonymous, List<String> vibeTags,
                              String caption, Instant createdAt, int count) {
}
