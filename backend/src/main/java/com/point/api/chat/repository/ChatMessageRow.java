package com.point.api.chat.repository;

import java.time.Instant;
import java.util.UUID;

/** Projeção de leitura: mensagem + autor (autor nulo se a conta foi excluída). */
public record ChatMessageRow(
        Long id,
        UUID userId,
        String authorName,
        String authorUsername,
        String content,
        Instant createdAt) {
}
