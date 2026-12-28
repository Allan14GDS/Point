package com.point.api.owner.web.dto;

import com.point.api.establishment.web.dto.OperatingStatusResponse;
import com.point.api.establishment.web.dto.RegularHoursResponse;

import java.util.List;
import java.util.UUID;

/**
 * Perfil editável + grade semanal. {@code manageable} = assinatura ACTIVE/TRIAL: se falso, o painel é somente
 * leitura (toda alteração responde 403 SUBSCRIPTION_INACTIVE).
 */
public record OwnerEstablishmentDetail(UUID id, String name, String slug, String category, int priceTier,
                                       String description, String address, String neighborhood, String city,
                                       String state, String timezone, List<String> ambienceTags,
                                       String instagramHandle, String menuUrl, String subscriptionStatus,
                                       boolean manageable, OperatingStatusResponse status,
                                       List<RegularHoursResponse> regularHours) {
}
