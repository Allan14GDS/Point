package com.point.api.event.repository;

import com.point.api.event.domain.EventPromo;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventPromoRepository extends JpaRepository<EventPromo, UUID> {

    Optional<EventPromo> findByIdAndEstablishmentId(UUID id, UUID establishmentId);

    /**
     * Eventos vigentes do local em ordem cronológica (usa ix_events_establishment_start). Vigente = não terminou;
     * sem {@code ends_at}, vale {@code starts_at > openEndedFrom} (agora menos a duração presumida).
     */
    @Query("""
            select e from EventPromo e
            where e.establishmentId = :establishmentId
              and ((e.endsAt is not null and e.endsAt > :now) or (e.endsAt is null and e.startsAt > :openEndedFrom))
            order by e.startsAt, e.id""")
    Slice<EventPromo> findCurrent(@Param("establishmentId") UUID establishmentId, @Param("now") Instant now,
                                  @Param("openEndedFrom") Instant openEndedFrom, Pageable pageable);

    /** Quantos eventos vigentes cada local tem, em lote (painel do dono). */
    @Query("""
            select new com.point.api.event.repository.EventCount(e.establishmentId, count(e))
            from EventPromo e
            where e.establishmentId in :ids
              and ((e.endsAt is not null and e.endsAt > :now) or (e.endsAt is null and e.startsAt > :openEndedFrom))
            group by e.establishmentId""")
    List<EventCount> countCurrent(@Param("ids") Collection<UUID> establishmentIds, @Param("now") Instant now,
                                  @Param("openEndedFrom") Instant openEndedFrom);

    /** Vigentes que começam antes de {@code horizon}, de vários locais de uma vez (destaque da descoberta). */
    @Query("""
            select e from EventPromo e
            where e.establishmentId in :ids and e.startsAt < :horizon
              and ((e.endsAt is not null and e.endsAt > :now) or (e.endsAt is null and e.startsAt > :openEndedFrom))
            order by e.startsAt, e.id""")
    List<EventPromo> findFeaturedCandidates(@Param("ids") Collection<UUID> establishmentIds,
                                            @Param("now") Instant now, @Param("openEndedFrom") Instant openEndedFrom,
                                            @Param("horizon") Instant horizon);

    /**
     * Agenda da cidade: ids dos eventos vigentes de locais ACTIVE/TRIAL, em ordem cronológica, já filtrados por
     * janela (no fuso de cada local) e tipo. {@code limit}/{@code offset} fazem a paginação (peça uma linha a mais
     * para saber se há próxima página). O restante (eventos, locais, contagens) é carregado em lote.
     *
     * <p>{@code window}: ALL | TODAY | TOMORROW | WEEKEND. Fim de semana = sábado e domingo; se hoje é domingo,
     * começa no sábado anterior.
     */
    @Query(value = """
            select e.id
            from events_and_promos e
            join establishments s on s.id = e.establishment_id
            cross join lateral (select (cast(:now as timestamptz) at time zone s.timezone)::date as today) t
            cross join lateral (select t.today + (case when extract(dow from t.today) = 0 then -1
                                                       else 6 - extract(dow from t.today)::int end) as sat) w
            where s.subscription_status in ('ACTIVE', 'TRIAL')
              and ((e.ends_at is not null and e.ends_at > cast(:now as timestamptz))
                   or (e.ends_at is null and e.starts_at > cast(:openEndedFrom as timestamptz)))
              and (cast(:type as varchar) is null or e.type = cast(:type as varchar))
              and (cast(:window as varchar) = 'ALL'
                   or (cast(:window as varchar) = 'TODAY' and (e.starts_at at time zone s.timezone)::date <= t.today)
                   or (cast(:window as varchar) = 'TOMORROW' and (e.starts_at at time zone s.timezone)::date = t.today + 1)
                   or (cast(:window as varchar) = 'WEEKEND' and (e.starts_at at time zone s.timezone)::date between w.sat and w.sat + 1))
            order by e.starts_at, e.id
            limit :limit offset :offset""", nativeQuery = true)
    List<UUID> findAgendaIds(@Param("now") Instant now, @Param("openEndedFrom") Instant openEndedFrom,
                             @Param("window") String window, @Param("type") String type,
                             @Param("limit") int limit, @Param("offset") long offset);
}
