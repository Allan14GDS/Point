package com.point.api.common.web;

import java.util.List;

/** Página numerada (para listagens ordenadas sem cursor). {@code page} começa em 0. */
public record PageResponse<T>(List<T> items, int page, int size, boolean hasNext) {
}
