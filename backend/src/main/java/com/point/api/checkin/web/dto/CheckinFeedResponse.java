package com.point.api.checkin.web.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * "Como está agora": check-ins públicos da noite operacional atual (mais recentes primeiro) e o resumo da noite.
 *
 * @param totalCount     todas as pessoas com check-in na noite (públicas + anônimas)
 * @param anonymousCount quantas dessas são anônimas (sem identidade em lugar nenhum)
 * @param topVibes       tags mais marcadas na noite (todas as pessoas), da mais para a menos frequente
 */
public record CheckinFeedResponse(LocalDate operationalDate, String timezone, int totalCount, int anonymousCount,
                                  List<VibeCountResponse> topVibes, List<CheckinFeedItem> items,
                                  int page, int size, boolean hasNext) {
}
