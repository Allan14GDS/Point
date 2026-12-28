package com.point.api.checkin.web.dto;

import com.point.api.checkin.domain.VibeTags;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Tudo opcional: {@code anonymous} ausente = público; {@code vibeTags} limitado a {@link VibeTags#ALLOWED}
 * (até {@value VibeTags#MAX_PER_CHECKIN}); {@code caption} até {@value VibeTags#MAX_CAPTION_LENGTH} caracteres.
 */
public record CheckinRequest(
        Boolean anonymous,
        @Size(max = VibeTags.MAX_PER_CHECKIN, message = "no máximo 3 tags") List<String> vibeTags,
        @Size(max = VibeTags.MAX_CAPTION_LENGTH) String caption) {

    public boolean isAnonymous() {
        return Boolean.TRUE.equals(anonymous);
    }
}
