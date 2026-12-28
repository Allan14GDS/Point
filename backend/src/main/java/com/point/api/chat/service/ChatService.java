package com.point.api.chat.service;

import com.point.api.chat.domain.ChatMessage;
import com.point.api.chat.repository.ChatMessageRepository;
import com.point.api.chat.repository.ChatMessageRow;
import com.point.api.chat.web.dto.ChatAuthorResponse;
import com.point.api.chat.web.dto.ChatMessagePageResponse;
import com.point.api.chat.web.dto.ChatMessageResponse;
import com.point.api.common.error.ApiException;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.establishment.web.dto.OperatingStatusResponse;
import com.point.api.user.domain.User;
import com.point.api.user.repository.UserRepository;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Chat por estabelecimento e noite operacional.
 *
 * <ul>
 *   <li>Escrita: só enquanto o estabelecimento está ABERTO segundo o {@link OperatingHoursService}
 *       (horário padrão + exceção da data + virada da madrugada), avaliado no relógio do servidor.
 *       Fora disso: HTTP 403 com code {@code CHAT_CLOSED}.</li>
 *   <li>Escrita também exige assinatura ACTIVE ou TRIAL: PAST_DUE/CANCELED retornam 403
 *       {@code SUBSCRIPTION_INACTIVE}.</li>
 *   <li>Leitura: sempre permitida — as mensagens continuam persistidas após o fechamento.</li>
 * </ul>
 */
@Service
public class ChatService {

    public static final int DEFAULT_PAGE_SIZE = 50;
    public static final int MAX_PAGE_SIZE = 100;

    private final EstablishmentRepository establishmentRepository;
    private final OperatingHoursService operatingHoursService;
    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public ChatService(EstablishmentRepository establishmentRepository,
                       OperatingHoursService operatingHoursService,
                       ChatMessageRepository chatMessageRepository,
                       UserRepository userRepository,
                       Clock clock) {
        this.establishmentRepository = establishmentRepository;
        this.operatingHoursService = operatingHoursService;
        this.chatMessageRepository = chatMessageRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OperatingStatusResponse getStatus(UUID establishmentId) {
        Establishment establishment = findEstablishment(establishmentId);
        return OperatingStatusResponse.from(operatingHoursService.statusAt(establishment, clock.instant()));
    }

    @Transactional
    public ChatMessageResponse sendMessage(UUID establishmentId, UUID userId, String rawContent) {
        String content = rawContent == null ? "" : rawContent.strip();
        if (content.isEmpty()) {
            throw ApiException.badRequest("EMPTY_MESSAGE", "A mensagem não pode ser vazia.");
        }

        Establishment establishment = findEstablishment(establishmentId);
        if (!establishment.getSubscriptionStatus().isServiceable()) {
            throw ApiException.subscriptionInactive();
        }
        // Mesmo instante para a decisão e para o created_at: a mensagem gravada sempre cai dentro da janela.
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        OperatingStatus status = operatingHoursService.statusAt(establishment, now);
        if (!status.open()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CHAT_CLOSED",
                    "O chat de %s está encerrado no momento.".formatted(establishment.getName()));
        }

        User author = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND",
                        "Usuário do token não encontrado."));

        ChatMessage saved = chatMessageRepository.save(
                new ChatMessage(establishmentId, userId, status.operationalDate(), content, now));

        return new ChatMessageResponse(saved.getId(),
                new ChatAuthorResponse(author.getId(), author.getName(), author.getUsername()),
                saved.getContent(), saved.getCreatedAt());
    }

    /**
     * @param operationalDate noite desejada; nulo = noite operacional atual (ou a última, se fechado
     *                        de madrugada antes da virada)
     * @param cursor          id da mensagem mais antiga já recebida ({@code nextCursor} da página anterior)
     */
    @Transactional(readOnly = true)
    public ChatMessagePageResponse listMessages(UUID establishmentId, LocalDate operationalDate,
                                                String cursor, Integer size) {
        Establishment establishment = findEstablishment(establishmentId);
        LocalDate date = operationalDate != null
                ? operationalDate
                : operatingHoursService.statusAt(establishment, clock.instant()).operationalDate();
        int pageSize = size == null ? DEFAULT_PAGE_SIZE : Math.clamp(size, 1, MAX_PAGE_SIZE);

        // Busca um item a mais para saber se existe próxima página.
        Limit limit = Limit.of(pageSize + 1);
        List<ChatMessageRow> rows;
        if (cursor == null || cursor.isBlank()) {
            rows = chatMessageRepository.findLatest(establishmentId, date, limit);
        } else {
            rows = chatMessageRepository.findBefore(establishmentId, date, parseCursor(cursor), limit);
        }

        boolean hasMore = rows.size() > pageSize;
        List<ChatMessageRow> page = hasMore ? rows.subList(0, pageSize) : rows;
        String nextCursor = null;
        if (hasMore) {
            nextCursor = String.valueOf(page.getLast().id());
        }

        return new ChatMessagePageResponse(date, page.stream().map(ChatService::toResponse).toList(), nextCursor);
    }

    private Establishment findEstablishment(UUID id) {
        return establishmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("ESTABLISHMENT_NOT_FOUND", "Estabelecimento não encontrado."));
    }

    private static ChatMessageResponse toResponse(ChatMessageRow row) {
        ChatAuthorResponse author = row.userId() == null
                ? null
                : new ChatAuthorResponse(row.userId(), row.authorName(), row.authorUsername());
        return new ChatMessageResponse(row.id(), author, row.content(), row.createdAt());
    }

    private static long parseCursor(String cursor) {
        try {
            long id = Long.parseLong(cursor.strip());
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ignored) {
            // cai no erro abaixo
        }
        throw ApiException.badRequest("INVALID_CURSOR", "Cursor de paginação inválido.");
    }
}
