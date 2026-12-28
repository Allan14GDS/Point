package com.point.api.owner.web.dto;

import com.point.api.establishment.web.dto.OperatingStatusResponse;

import java.util.UUID;

/**
 * Local do dono com o resumo da noite.
 *
 * @param checkinsTonight check-ins (públicos + anônimos) na noite operacional vigente
 * @param currentEvents   eventos/promos vigentes (em andamento ou futuros)
 */
public record OwnerEstablishmentSummary(UUID id, String name, String slug, String category, String neighborhood,
                                        String city, String timezone, String subscriptionStatus,
                                        OperatingStatusResponse status, int checkinsTonight, int currentEvents) {
}
