package com.point.api.establishment.repository;

import com.point.api.establishment.domain.EstablishmentHourOverride;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface HourOverrideRepository extends JpaRepository<EstablishmentHourOverride, UUID> {

    List<EstablishmentHourOverride> findByEstablishmentIdAndOverrideDateBetween(UUID establishmentId,
                                                                                LocalDate from,
                                                                                LocalDate to);

    /** Carga em lote (uma consulta) para a listagem. */
    List<EstablishmentHourOverride> findByEstablishmentIdInAndOverrideDateBetween(Collection<UUID> establishmentIds,
                                                                                  LocalDate from,
                                                                                  LocalDate to);

    boolean existsByEstablishmentIdAndOverrideDate(UUID establishmentId, LocalDate overrideDate);

    /** Exceções a partir de uma data, em ordem cronológica (usa uq_hour_overrides_date). */
    Slice<EstablishmentHourOverride> findByEstablishmentIdAndOverrideDateGreaterThanEqual(UUID establishmentId,
                                                                                         LocalDate from,
                                                                                         Pageable pageable);

    /** Cria ou atualiza a exceção da data de forma atômica ({@code ON CONFLICT}): sem corrida nem 500. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into establishment_hour_overrides
                (id, establishment_id, override_date, open_time, close_time, closes_next_day, is_closed, reason, created_at)
            values (:id, :establishmentId, :date, :openTime, :closeTime, :closesNextDay, :closed, :reason, :createdAt)
            on conflict (establishment_id, override_date) do update set
                open_time = excluded.open_time, close_time = excluded.close_time,
                closes_next_day = excluded.closes_next_day, is_closed = excluded.is_closed, reason = excluded.reason""",
            nativeQuery = true)
    int upsert(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId, @Param("date") LocalDate date,
               @Param("openTime") LocalTime openTime, @Param("closeTime") LocalTime closeTime,
               @Param("closesNextDay") boolean closesNextDay, @Param("closed") boolean closed,
               @Param("reason") String reason, @Param("createdAt") Instant createdAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EstablishmentHourOverride o where o.establishmentId = :establishmentId and o.overrideDate = :date")
    int deleteByDate(@Param("establishmentId") UUID establishmentId, @Param("date") LocalDate date);
}
