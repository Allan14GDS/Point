package com.point.api.chat.web.dto;

import java.time.Instant;

/** {@code author} é nulo quando a conta do autor foi excluída (LGPD). */
public record ChatMessageResponse(Long id, ChatAuthorResponse author, String content, Instant createdAt) {
}
