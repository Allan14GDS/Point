package com.point.api.establishment.repository;

import com.point.api.establishment.domain.Establishment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import java.util.UUID;

public interface EstablishmentRepository extends JpaRepository<Establishment, UUID>, JpaSpecificationExecutor<Establishment> {

    /** Locais do dono (usa ix_establishments_owner). */
    Slice<Establishment> findByOwnerId(UUID ownerId, Pageable pageable);
}
