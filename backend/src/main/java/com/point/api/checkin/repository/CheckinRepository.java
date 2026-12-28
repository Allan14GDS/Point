package com.point.api.checkin.repository;

import com.point.api.checkin.domain.Checkin;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CheckinRepository extends JpaRepository<Checkin, UUID> {

    Optional<Checkin> findByUserIdAndEstablishmentIdAndOperationalDate(UUID userId, UUID establishmentId,
                                                                      LocalDate operationalDate);

    long countByEstablishmentIdAndOperationalDate(UUID establishmentId, LocalDate operationalDate);

    /** Contagem em lote (uma consulta) para a listagem. Usa ix_checkins_date_establishment. */
    @Query("""
            select new com.point.api.checkin.repository.CheckinCount(c.establishmentId, c.operationalDate, count(c))
            from Checkin c
            where c.operationalDate in :dates and c.establishmentId in :ids
            group by c.establishmentId, c.operationalDate""")
    List<CheckinCount> countByNights(@Param("ids") Collection<UUID> establishmentIds,
                                     @Param("dates") Collection<LocalDate> operationalDates);

    long countByEstablishmentIdAndOperationalDateAndAnonymousTrue(UUID establishmentId, LocalDate operationalDate);

    /** Feed público da noite (só check-ins não anônimos), ordenado pelo Pageable. Usa ix_checkins_establishment_date. */
    Slice<Checkin> findByEstablishmentIdAndOperationalDateAndAnonymousFalse(UUID establishmentId,
                                                                           LocalDate operationalDate,
                                                                           Pageable pageable);

    /** Tags mais marcadas da noite (anônimos entram: o agregado não identifica ninguém). */
    @Query(value = """
            select t.tag as tag, count(*) as total
            from checkins c, jsonb_array_elements_text(c.vibe_tags) as t(tag)
            where c.establishment_id = :establishmentId and c.operational_date = :date
            group by t.tag
            order by count(*) desc, t.tag
            limit :max""", nativeQuery = true)
    List<VibeCount> topVibes(@Param("establishmentId") UUID establishmentId, @Param("date") LocalDate operationalDate,
                             @Param("max") int max);

    List<Checkin> findByUserIdAndEstablishmentIdInAndOperationalDateIn(UUID userId, Collection<UUID> establishmentIds,
                                                                      Collection<LocalDate> operationalDates);
}
