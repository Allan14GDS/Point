package com.point.api.common.web;

/** Normalização do parâmetro {@code page}. */
public final class Pages {

    /** Com o maior {@code size} aceito (100), o offset ainda cabe num {@code int}. */
    public static final int MAX_PAGE = 1_000_000;

    private Pages() {
    }

    /** Ausente ou negativa = 0; absurda = {@link #MAX_PAGE} (página vazia em vez de erro). */
    public static int index(Integer page) {
        return page == null ? 0 : Math.clamp(page, 0, MAX_PAGE);
    }
}
