package com.point.api.chat.web.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Página de mensagens, da mais recente para a mais antiga.
 * {@code nextCursor} (id da mais antiga, como texto) nulo = não há mensagens mais antigas.
 * Para a próxima página: {@code ?cursor=<nextCursor>}.
 */
public record ChatMessagePageResponse(
        LocalDate operationalDate,
        List<ChatMessageResponse> items,
        String nextCursor) {
}
