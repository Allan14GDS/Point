package com.point.api.establishment.service;

import com.point.api.checkin.service.CheckinStats;
import com.point.api.checkin.service.CheckinStatsService;
import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.SubscriptionStatus;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.repository.HourOverrideRepository;
import com.point.api.establishment.repository.RegularHoursRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.establishment.schedule.OperatingWindow;
import com.point.api.establishment.schedule.ScheduleSource;
import com.point.api.establishment.web.dto.EstablishmentSummaryResponse;
import com.point.api.event.service.FeaturedEventService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EstablishmentQueryServiceTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final Instant NOW = Instant.parse("2026-12-12T01:00:00Z");
    private static final LocalDate NIGHT = LocalDate.of(2026, 12, 11);

    @Mock
    private EstablishmentRepository establishmentRepository;
    @Mock
    private OperatingHoursService operatingHoursService;
    @Mock
    private CheckinStatsService checkinStatsService;
    @Mock
    private FeaturedEventService featuredEventService;
    @Mock
    private RegularHoursRepository regularHoursRepository;
    @Mock
    private HourOverrideRepository hourOverrideRepository;
    @Mock
    private Clock clock;

    @InjectMocks
    private EstablishmentQueryService queryService;

    /** Estados e contagens por local, montados por teste e devolvidos pelos mocks em lote. */
    private final Map<UUID, OperatingStatus> statuses = new HashMap<>();
    private final Map<UUID, CheckinStats> stats = new HashMap<>();

    @BeforeEach
    void setUp() {
        lenient().when(clock.instant()).thenReturn(NOW);
    }

    private Establishment local(String nome, boolean aberto, int checkins) {
        Establishment e = mock(Establishment.class);
        UUID id = UUID.randomUUID();
        // lenient: nem todo teste chega a montar o card (ex.: página fora do intervalo).
        lenient().when(e.getId()).thenReturn(id);
        lenient().when(e.getName()).thenReturn(nome);
        lenient().when(e.getZoneId()).thenReturn(SP);
        statuses.put(id, aberto ? OperatingStatus.openIn(new OperatingWindow(NIGHT,
                ZonedDateTime.of(NIGHT.atTime(18, 0), SP), ZonedDateTime.of(NIGHT.plusDays(1).atTime(5, 0), SP),
                ScheduleSource.REGULAR, null), NIGHT) : OperatingStatus.closed(NIGHT, null));
        stats.put(id, new CheckinStats(checkins, false, false));
        return e;
    }

    private void descobertaRetorna(Establishment... candidatos) {
        when(establishmentRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(candidatos));
        when(operatingHoursService.statusesAt(anyCollection(), any(Instant.class))).thenReturn(statuses);
        when(checkinStatsService.statsFor(any(), any())).thenReturn(stats);
    }

    private static List<String> nomes(PageResponse<EstablishmentSummaryResponse> page) {
        return page.items().stream().map(EstablishmentSummaryResponse::name).toList();
    }

    @Test
    void deveOrdenarAbertosPrimeiroDepoisMaisCheckinsEPorFimNomeQuandoListarDescoberta() {
        // Arrange
        Establishment fechadoMuitoMovimento = local("Alfa Fechado", false, 30);
        Establishment abertoPoucoMovimento = local("Zeta Aberto", true, 2);
        Establishment abertoMuitoMovimento = local("Beta Aberto", true, 7);
        descobertaRetorna(fechadoMuitoMovimento, abertoPoucoMovimento, abertoMuitoMovimento);
        when(featuredEventService.featuredFor(anyCollection(), any(Instant.class))).thenReturn(Map.of());

        // Act
        PageResponse<EstablishmentSummaryResponse> page = queryService.list(null, null, null, null, null, null, null, null);

        // Assert
        assertEquals(List.of("Beta Aberto", "Zeta Aberto", "Alfa Fechado"), nomes(page));
        assertEquals(7, page.items().getFirst().checkinCount());
    }

    @Test
    void deveLancarInvalidCategorySemConsultarRepositorioQuandoCategoriaForDesconhecida() {
        // Arrange (nenhum stub: a validação acontece antes da consulta)

        // Act
        ApiException ex = assertThrows(ApiException.class,
                () -> queryService.list(null, "karaoke", null, null, null, null, null, null));

        // Assert
        assertEquals("INVALID_CATEGORY", ex.getCode());
        assertEquals(400, ex.getStatus().value());
        assertEquals("Categoria desconhecida: karaoke", ex.getMessage());
        verify(establishmentRepository, never()).findAll(any(Specification.class), any(Sort.class));
    }

    @ParameterizedTest
    @EnumSource(value = SubscriptionStatus.class, names = {"PAST_DUE", "CANCELED"})
    void deveLancarSubscriptionInactiveSemCalcularStatusQuandoDetalharEstabelecimentoComAssinaturaInativa(
            SubscriptionStatus assinatura) {
        // Arrange
        UUID id = UUID.randomUUID();
        Establishment inativo = mock(Establishment.class);
        when(inativo.getSubscriptionStatus()).thenReturn(assinatura);
        when(establishmentRepository.findById(id)).thenReturn(Optional.of(inativo));

        // Act
        ApiException ex = assertThrows(ApiException.class, () -> queryService.get(id, null));

        // Assert
        assertEquals("SUBSCRIPTION_INACTIVE", ex.getCode());
        assertEquals(403, ex.getStatus().value());
        assertEquals("Este estabelecimento não está disponível no momento (assinatura inativa).", ex.getMessage());
        verify(operatingHoursService, never()).statusAt(any(), any());
    }

    @Test
    void deveRetornarListaVaziaSemErroQuandoOpenNowForVerdadeiroENenhumLocalEstiverAberto() {
        // Arrange
        descobertaRetorna(local("Alfa", false, 5), local("Beta", false, 9));
        when(featuredEventService.featuredFor(anyCollection(), any(Instant.class))).thenReturn(Map.of());

        // Act
        PageResponse<EstablishmentSummaryResponse> page = queryService.list(null, null, true, null, null, null, null, null);

        // Assert
        assertTrue(page.items().isEmpty());
        assertFalse(page.hasNext());
        assertEquals(0, page.page());
    }

    @Test
    void deveDesempatarPorNomeEmOrdemAlfabeticaQuandoLocaisAbertosTiveremMesmoCheckinCount() {
        // Arrange
        descobertaRetorna(local("cora", true, 3), local("Bravo", true, 3), local("Alfa", true, 3));
        when(featuredEventService.featuredFor(anyCollection(), any(Instant.class))).thenReturn(Map.of());

        // Act
        PageResponse<EstablishmentSummaryResponse> page = queryService.list(null, null, null, null, null, null, null, null);

        // Assert
        assertEquals(List.of("Alfa", "Bravo", "cora"), nomes(page)); // A-Z sem distinguir maiúsculas
    }

    @Test
    void deveRetornarListaVaziaQuandoPaginaSolicitadaForAlemDaUltima() {
        // Arrange
        descobertaRetorna(local("Alfa", true, 3), local("Bravo", true, 2), local("Cora", true, 1));
        when(featuredEventService.featuredFor(anyCollection(), any(Instant.class))).thenReturn(Map.of());

        // Act
        PageResponse<EstablishmentSummaryResponse> ultima = queryService.list(null, null, null, null, null, 0, 3, null);
        PageResponse<EstablishmentSummaryResponse> alemDaUltima = queryService.list(null, null, null, null, null, 1, 3, null);

        // Assert
        assertEquals(3, ultima.items().size());
        assertFalse(ultima.hasNext());
        assertTrue(alemDaUltima.items().isEmpty());
        assertFalse(alemDaUltima.hasNext());
        assertEquals(1, alemDaUltima.page());
    }

    @Test
    void excecaoExibidaEhADaDataDaSessaoEmAndamentoMesmoQueANoiteSejaAAnterior() {
        // Sessão da linha de sábado (00:00-04:00): a noite operacional é a de sexta, a exceção é a de sábado.
        UUID id = UUID.randomUUID();
        Establishment bar = mock(Establishment.class);
        lenient().when(bar.getId()).thenReturn(id);
        lenient().when(bar.getZoneId()).thenReturn(SP);
        when(bar.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
        when(establishmentRepository.findById(id)).thenReturn(Optional.of(bar));
        LocalDate saturday = NIGHT.plusDays(1);
        when(operatingHoursService.statusAt(any(), any())).thenReturn(OperatingStatus.openIn(new OperatingWindow(saturday,
                ZonedDateTime.of(saturday.atTime(0, 0), SP), ZonedDateTime.of(saturday.atTime(4, 0), SP),
                ScheduleSource.OVERRIDE, "Madrugada"), NIGHT));

        queryService.get(id, null);

        verify(hourOverrideRepository).findByEstablishmentIdAndOverrideDateBetween(id, saturday, saturday);
    }
}
