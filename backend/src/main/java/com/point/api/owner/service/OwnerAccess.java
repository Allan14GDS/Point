package com.point.api.owner.service;

import com.point.api.common.error.ApiException;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.repository.EstablishmentRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Regras de posse do painel B2B. A role no JWT só abre a porta ({@code @PreAuthorize}); quem manda é o
 * {@code owner_id} do banco, conferido em toda operação (nem ADMIN escapa: gestão é sempre "do meu point").
 */
@Component
public class OwnerAccess {

    private final EstablishmentRepository establishmentRepository;

    public OwnerAccess(EstablishmentRepository establishmentRepository) {
        this.establishmentRepository = establishmentRepository;
    }

    /** Leitura: o local existe (404) e é do usuário (403 FORBIDDEN). Vale mesmo com assinatura inativa. */
    public Establishment requireOwned(UUID establishmentId, UUID userId) {
        Establishment establishment = establishmentRepository.findById(establishmentId)
                .orElseThrow(() -> ApiException.notFound("ESTABLISHMENT_NOT_FOUND", "Estabelecimento não encontrado."));
        if (!establishment.getOwnerId().equals(userId)) {
            throw ApiException.forbidden("Este estabelecimento não pertence à sua conta.");
        }
        return establishment;
    }

    /** Gestão (alterações): além da posse, assinatura ACTIVE/TRIAL (403 SUBSCRIPTION_INACTIVE). */
    public Establishment requireManageable(UUID establishmentId, UUID userId) {
        Establishment establishment = requireOwned(establishmentId, userId);
        if (!establishment.getSubscriptionStatus().isServiceable()) {
            throw ApiException.subscriptionInactive();
        }
        return establishment;
    }

    /**
     * Como {@link #requireManageable}, e serializa as alterações de horário do mesmo local até o commit: sem a
     * trava, substituições simultâneas da grade colidem (ou se misturam) e o upsert de exceção responde 201 duas vezes.
     */
    public Establishment requireManageableForUpdate(UUID establishmentId, UUID userId) {
        Establishment establishment = requireManageable(establishmentId, userId);
        establishmentRepository.lockById(establishmentId);
        return establishment;
    }
}
