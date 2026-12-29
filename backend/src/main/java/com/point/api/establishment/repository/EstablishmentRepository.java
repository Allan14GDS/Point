package com.point.api.establishment.repository;

import com.point.api.establishment.domain.Establishment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import java.util.Optional;
import java.util.UUID;

public interface EstablishmentRepository extends JpaRepository<Establishment, UUID>, JpaSpecificationExecutor<Establishment> {

    /** Locais do dono (usa ix_establishments_owner). */
    Slice<Establishment> findByOwnerId(UUID ownerId, Pageable pageable);

    /**
     * Trava a linha do local até o fim da transação. {@code NO KEY UPDATE} não bloqueia os inserts que só
     * referenciam o local (check-ins, chat).
     */
    @Query(value = "select id from establishments where id = :id for no key update", nativeQuery = true)
    Optional<UUID> lockById(@Param("id") UUID id);
}
