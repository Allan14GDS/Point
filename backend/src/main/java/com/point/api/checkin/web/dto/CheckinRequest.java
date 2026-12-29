package com.point.api.checkin.web.dto;

import com.point.api.checkin.domain.VibeTags;

import java.util.List;

/**
 * Tudo opcional: {@code anonymous} ausente = público; {@code vibeTags} limitado a {@link VibeTags#ALLOWED}
 * (até {@value VibeTags#MAX_PER_CHECKIN}); {@code caption} até {@value VibeTags#MAX_CAPTION_LENGTH} caracteres. Os limites são
 * validados no {@code CheckinService} (sem Bean Validation) para a resposta levar o {@code code} documentado.
 */
public record CheckinRequest(Boolean anonymous, List<String> vibeTags, String caption) {

    public boolean isAnonymous() {
        return Boolean.TRUE.equals(anonymous);
    }
}
