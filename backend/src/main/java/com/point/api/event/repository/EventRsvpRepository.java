package com.point.api.event.repository;

import com.point.api.event.domain.EventRsvp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EventRsvpRepository extends JpaRepository<EventRsvp, UUID> {

    /** Contagem por evento e status, em lote (usa ix_event_rsvps_event_status). */
    @Query("""
            select new com.point.api.event.repository.RsvpCount(r.eventId, r.status, count(r))
            from EventRsvp r where r.eventId in :eventIds group by r.eventId, r.status""")
    List<RsvpCount> countByEvents(@Param("eventIds") Collection<UUID> eventIds);

    List<EventRsvp> findByUserIdAndEventIdIn(UUID userId, Collection<UUID> eventIds);

    /**
     * Registra ou troca o RSVP de forma atômica ({@code ON CONFLICT}): requisições simultâneas do mesmo usuário
     * nunca violam {@code uq_event_rsvps_user} nem geram erro 500; vale a última escrita.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into event_rsvps (id, event_id, user_id, status, created_at)
            values (:id, :eventId, :userId, :status, :createdAt)
            on conflict (event_id, user_id) do update set status = excluded.status""", nativeQuery = true)
    int upsert(@Param("id") UUID id, @Param("eventId") UUID eventId, @Param("userId") UUID userId,
               @Param("status") String status, @Param("createdAt") Instant createdAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EventRsvp r where r.eventId = :eventId and r.userId = :userId")
    int deleteRsvp(@Param("eventId") UUID eventId, @Param("userId") UUID userId);
}
