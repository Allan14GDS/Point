package com.point.api.chat.repository;

import com.point.api.chat.domain.ChatMessage;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Leitura paginada por cursor (keyset) no id BIGINT (IDENTITY, crescente na ordem de inserção),
 * servida pelo índice ix_chat_messages_room_id. Evita OFFSET, que degrada em salas movimentadas.
 */
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    String SELECT_ROWS = """
            select new com.point.api.chat.repository.ChatMessageRow(
                m.id, m.userId, u.name, u.username, m.content, m.createdAt)
            from ChatMessage m
            left join User u on u.id = m.userId
            where m.establishmentId = :establishmentId
              and m.operationalDate = :operationalDate
              and m.deleted = false
            """;

    @Query(SELECT_ROWS + " order by m.id desc")
    List<ChatMessageRow> findLatest(@Param("establishmentId") UUID establishmentId,
                                    @Param("operationalDate") LocalDate operationalDate,
                                    Limit limit);

    @Query(SELECT_ROWS + " and m.id < :beforeId order by m.id desc")
    List<ChatMessageRow> findBefore(@Param("establishmentId") UUID establishmentId,
                                    @Param("operationalDate") LocalDate operationalDate,
                                    @Param("beforeId") long beforeId,
                                    Limit limit);
}
