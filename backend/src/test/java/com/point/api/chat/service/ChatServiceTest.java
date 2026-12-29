package com.point.api.chat.service;

import com.point.api.chat.domain.ChatMessage;
import com.point.api.chat.repository.ChatMessageRepository;
import com.point.api.chat.web.dto.ChatMessagePageResponse;
import com.point.api.chat.web.dto.ChatMessageResponse;
import com.point.api.common.error.ApiException;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.SubscriptionStatus;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.establishment.schedule.OperatingWindow;
import com.point.api.establishment.schedule.ScheduleSource;
import com.point.api.user.domain.User;
import com.point.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Limit;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    private static final UUID ESTABLISHMENT_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate FRIDAY = LocalDate.of(2026, 12, 11);
    private static final Instant NOW = Instant.parse("2026-12-12T04:30:00Z"); // 01:30 de sábado em SP

    @Mock
    private EstablishmentRepository establishmentRepository;
    @Mock
    private OperatingHoursService operatingHoursService;
    @Mock
    private ChatMessageRepository chatMessageRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private Clock clock;
    @Mock
    private Establishment establishment;

    @InjectMocks
    private ChatService chatService;

    @BeforeEach
    void setUp() {
        // lenient: o caso de mensagem vazia é rejeitado antes de buscar o estabelecimento.
        lenient().when(establishmentRepository.findById(ESTABLISHMENT_ID)).thenReturn(Optional.of(establishment));
    }

    private static OperatingStatus abertoNaNoiteDeSexta(ScheduleSource source, String reason) {
        OperatingWindow window = new OperatingWindow(FRIDAY, ZonedDateTime.of(FRIDAY.atTime(22, 0), SP),
                ZonedDateTime.of(FRIDAY.plusDays(1).atTime(5, 0), SP), source, reason);
        return OperatingStatus.openIn(window, FRIDAY);
    }

    private void autorAna() {
        User ana = org.mockito.Mockito.mock(User.class);
        when(ana.getId()).thenReturn(USER_ID);
        when(ana.getName()).thenReturn("Ana");
        when(ana.getUsername()).thenReturn("ana");
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(ana));
    }

    @ParameterizedTest
    @EnumSource(value = SubscriptionStatus.class, names = {"ACTIVE", "TRIAL"})
    void deveSalvarMensagemERetornarRespostaQuandoEstabelecimentoAbertoComAssinaturaServivel(SubscriptionStatus assinatura) {
        // Arrange
        when(establishment.getSubscriptionStatus()).thenReturn(assinatura);
        when(clock.instant()).thenReturn(NOW);
        when(operatingHoursService.statusAt(establishment, NOW)).thenReturn(abertoNaNoiteDeSexta(ScheduleSource.REGULAR, null));
        autorAna();
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        ChatMessageResponse response = chatService.sendMessage(ESTABLISHMENT_ID, USER_ID, "oi");

        // Assert
        verify(chatMessageRepository).save(any(ChatMessage.class));
        assertEquals("oi", response.content());
        assertEquals("ana", response.author().username());
    }

    @Test
    void deveGravarNaNoiteOperacionalDaJanelaAbertaComConteudoSemEspacosExternos() {
        // Arrange
        when(establishment.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
        when(clock.instant()).thenReturn(NOW);
        when(operatingHoursService.statusAt(establishment, NOW))
                .thenReturn(abertoNaNoiteDeSexta(ScheduleSource.OVERRIDE, "Especial DJ Areia"));
        autorAna();
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        chatService.sendMessage(ESTABLISHMENT_ID, USER_ID, "  pista lotada!  ");

        // Assert
        ArgumentCaptor<ChatMessage> salva = ArgumentCaptor.forClass(ChatMessage.class);
        verify(chatMessageRepository).save(salva.capture());
        assertEquals(FRIDAY, salva.getValue().getOperationalDate()); // 01:30 de sábado = noite de sexta
        assertEquals(NOW, salva.getValue().getCreatedAt());
        assertEquals("pista lotada!", salva.getValue().getContent());
        assertEquals(USER_ID, salva.getValue().getUserId());
    }

    @Test
    void deveLancarChatClosedSemSalvarQuandoEstabelecimentoEstiverFechado() {
        // Arrange
        when(establishment.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
        when(establishment.getName()).thenReturn("Bar da Praia");
        when(clock.instant()).thenReturn(NOW);
        when(operatingHoursService.statusAt(establishment, NOW)).thenReturn(OperatingStatus.closed(FRIDAY, null));

        // Act
        ApiException ex = assertThrows(ApiException.class,
                () -> chatService.sendMessage(ESTABLISHMENT_ID, USER_ID, "tá cheio?"));

        // Assert
        assertEquals("CHAT_CLOSED", ex.getCode());
        assertEquals(403, ex.getStatus().value());
        assertEquals("O chat de Bar da Praia está encerrado no momento.", ex.getMessage());
        verify(chatMessageRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = SubscriptionStatus.class, names = {"PAST_DUE", "CANCELED"})
    void deveLancarSubscriptionInactiveSemConsultarHorarioNemSalvarQuandoAssinaturaEstiverInativa(SubscriptionStatus assinatura) {
        // Arrange
        when(establishment.getSubscriptionStatus()).thenReturn(assinatura);

        // Act
        ApiException ex = assertThrows(ApiException.class,
                () -> chatService.sendMessage(ESTABLISHMENT_ID, USER_ID, "oi"));

        // Assert
        assertEquals("SUBSCRIPTION_INACTIVE", ex.getCode());
        assertEquals(403, ex.getStatus().value());
        assertEquals("Este estabelecimento não está disponível no momento (assinatura inativa).", ex.getMessage());
        verify(operatingHoursService, never()).statusAt(any(), any());
        verify(chatMessageRepository, never()).save(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t\n  "})
    void deveLancarEmptyMessageSemSalvarQuandoMensagemForNulaVaziaOuEmBranco(String conteudo) {
        // Arrange (a validação ocorre antes de consultar o local; o limite de 1000 caracteres é Bean Validation no DTO)

        // Act
        ApiException ex = assertThrows(ApiException.class,
                () -> chatService.sendMessage(ESTABLISHMENT_ID, USER_ID, conteudo));

        // Assert
        assertEquals("EMPTY_MESSAGE", ex.getCode());
        assertEquals(400, ex.getStatus().value());
        assertEquals("A mensagem não pode ser vazia.", ex.getMessage());
        verify(chatMessageRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "-5", "0", "1.5"})
    void deveLancarInvalidCursorQuandoCursorNaoForInteiroPositivo(String cursor) {
        // Arrange (cursor inválido é rejeitado antes de qualquer consulta de mensagens)

        // Act
        ApiException ex = assertThrows(ApiException.class,
                () -> chatService.listMessages(ESTABLISHMENT_ID, FRIDAY, cursor, null));

        // Assert
        assertEquals("INVALID_CURSOR", ex.getCode());
        assertEquals("Cursor de paginação inválido.", ex.getMessage());
        verify(chatMessageRepository, never()).findBefore(any(), any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void deveRetornarColecaoVaziaSemProximoCursorQuandoNaoHouverMensagensNaNoiteOperacional() {
        // Arrange
        when(chatMessageRepository.findLatest(ESTABLISHMENT_ID, FRIDAY, Limit.of(ChatService.DEFAULT_PAGE_SIZE + 1)))
                .thenReturn(List.of());

        // Act
        ChatMessagePageResponse page = chatService.listMessages(ESTABLISHMENT_ID, FRIDAY, null, null);

        // Assert
        assertTrue(page.items().isEmpty());
        assertNull(page.nextCursor());
        assertEquals(FRIDAY, page.operationalDate());
    }
}
