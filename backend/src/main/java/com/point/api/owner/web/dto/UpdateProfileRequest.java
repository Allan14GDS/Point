package com.point.api.owner.web.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * PATCH parcial: campo ausente (nulo) = não muda. Nos opcionais (descrição, bairro, cardápio, Instagram),
 * texto vazio limpa o valor; em {@code ambienceTags}, lista vazia limpa.
 */
public record UpdateProfileRequest(
        @Size(max = 120) String name,
        @Size(max = 2000) String description,
        @Size(max = 100) String neighborhood,
        @Size(max = 255) String address,
        @Size(max = 500) String menuUrl,
        @Size(max = 31) String instagramHandle,
        @Size(max = 6, message = "no máximo 6 ambientes") List<String> ambienceTags,
        @Size(max = 30) String category,
        @Size(max = 64) String timezone) {
}
