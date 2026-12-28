package com.point.api.establishment.repository;

import com.point.api.establishment.domain.EstablishmentRegularHours;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RegularHoursRepository extends JpaRepository<EstablishmentRegularHours, UUID> {

    List<EstablishmentRegularHours> findByEstablishmentId(UUID establishmentId);

    /** Carga em lote (uma consulta) para a listagem. */
    List<EstablishmentRegularHours> findByEstablishmentIdIn(Collection<UUID> establishmentIds);

    /** Delete em massa (executa na hora, antes dos inserts): evita violar uq_regular_hours_day ao substituir a grade. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EstablishmentRegularHours h where h.establishmentId = :establishmentId")
    int deleteAllFor(@Param("establishmentId") UUID establishmentId);
}
