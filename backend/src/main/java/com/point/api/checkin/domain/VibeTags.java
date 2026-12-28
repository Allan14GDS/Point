package com.point.api.checkin.domain;

import java.util.Set;

/** Vocabulário fechado de "vibe da noite" (o frontend mostra o mesmo conjunto como chips). */
public final class VibeTags {

    public static final int MAX_PER_CHECKIN = 3;
    public static final int MAX_CAPTION_LENGTH = 280;

    public static final Set<String> ALLOWED = Set.of(
            "animado", "lotado", "tranquilo", "vazio", "musica_alta", "musica_ao_vivo",
            "dj", "intimista", "familiar", "fila", "promocao");

    private VibeTags() {
    }
}
