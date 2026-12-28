package com.point.api.checkin.web.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Check-in público. Anônimos nunca aparecem aqui. {@code createdAt} vem com o offset do fuso do local. */
public record CheckinFeedItem(UUID id, String username, String name, OffsetDateTime createdAt,
                              List<String> vibeTags, String caption) {
}
