package com.point.api.establishment.schedule;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Calculadora pura (sem dependências): instanciação/uso direto, sem mocks. */
class OperatingHoursCalculatorTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate FRIDAY = LocalDate.of(2026, 12, 11);
    private static final LocalDate SATURDAY = FRIDAY.plusDays(1);

    /** Agenda de teste: padrão por dia da semana + exceções por data (exceção vence). */
    private final Map<DayOfWeek, DailySchedule> regular = new EnumMap<>(DayOfWeek.class);
    private final Map<LocalDate, DailySchedule> overrides = new HashMap<>();

    private final Function<LocalDate, DailySchedule> schedule = date ->
            overrides.getOrDefault(date, regular.getOrDefault(date.getDayOfWeek(), DailySchedule.notConfigured()));

    private static DailySchedule hours(String open, String close) {
        return DailySchedule.open(LocalTime.parse(open), LocalTime.parse(close), ScheduleSource.REGULAR, null);
    }

    private static Instant at(LocalDate date, String time) {
        return LocalDateTime.of(date, LocalTime.parse(time)).atZone(SP).toInstant();
    }

    private static ZonedDateTime zdt(LocalDate date, String time) {
        return ZonedDateTime.of(date, LocalTime.parse(time), SP);
    }

    private OperatingStatus statusAt(Instant now) {
        return OperatingHoursCalculator.statusAt(now, SP, schedule);
    }

    @Nested
    class HorarioPadraoComViradaDaMadrugada {

        @Test
        void deveRetornarAbertoComHorarioDeFechamentoNoFusoQuandoInstanteEstiverDentroDaGradeSemanal() {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00"));

            // Act
            OperatingStatus status = statusAt(at(FRIDAY, "23:30"));

            // Assert
            assertTrue(status.open());
            assertEquals(FRIDAY, status.operationalDate());
            assertEquals(zdt(SATURDAY, "02:00"), status.currentWindow().closesAt());
            assertEquals(SP, status.currentWindow().closesAt().getZone());
            assertNull(status.nextWindow());
        }

        @Test
        void deveRetornarFechadoComProximaAberturaQuandoInstanteEstiverForaDaGradeSemanal() {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00"));

            // Act
            OperatingStatus status = statusAt(at(FRIDAY, "21:00"));

            // Assert
            assertFalse(status.open());
            assertEquals(FRIDAY, status.operationalDate());
            assertEquals(zdt(FRIDAY, "22:00"), status.nextWindow().opensAt());
            assertEquals(ScheduleSource.REGULAR, status.nextWindow().source());
        }

        @ParameterizedTest(name = "{0} {1} -> aberto={2}, noite operacional={3}")
        @CsvSource({
                "2026-12-11, 23:59, true,  2026-12-11",  // último minuto antes da meia-noite
                "2026-12-12, 00:00, true,  2026-12-11",  // meia-noite pertence à noite de sexta
                "2026-12-12, 01:59, true,  2026-12-11",  // 1 minuto antes de fechar
                "2026-12-12, 02:00, false, 2026-12-11"   // minuto exato do fechamento (semiaberto)
        })
        void deveCalcularStatusEDataOperacionalNasFronteirasQuandoExpedienteCruzarAMeiaNoite(
                LocalDate dia, String hora, boolean abertoEsperado, LocalDate noiteEsperada) {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00")); // closes_next_day

            // Act
            OperatingStatus status = statusAt(at(dia, hora));

            // Assert
            assertEquals(abertoEsperado, status.open());
            assertEquals(noiteEsperada, status.operationalDate());
        }

        @Test
        void deveInformarProximaAberturaDoSabadoQuandoFecharNoInstanteExatoDoFechamentoDeSexta() {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00"));
            regular.put(DayOfWeek.SATURDAY, hours("20:00", "03:00"));

            // Act
            OperatingStatus status = statusAt(at(SATURDAY, "02:00"));

            // Assert
            assertFalse(status.open());
            assertEquals(FRIDAY, status.operationalDate()); // ainda antes das 06:00
            assertEquals(zdt(SATURDAY, "20:00"), status.nextWindow().opensAt());
        }

        @Test
        void deveMudarDataOperacionalQuandoInstanteForPosteriorAoCorteDasSeisHoras() {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00"));

            // Act
            OperatingStatus status = statusAt(at(SATURDAY, "07:00"));

            // Assert
            assertFalse(status.open());
            assertEquals(SATURDAY, status.operationalDate());
        }

        @Test
        void deveTratarJanelaNoMesmoDiaComoIntervaloSemiabertoQuandoNaoCruzarAMeiaNoite() {
            // Arrange
            LocalDate sunday = FRIDAY.plusDays(2);
            regular.put(DayOfWeek.SUNDAY, hours("12:00", "18:00"));

            // Act
            boolean antesDeAbrir = statusAt(at(sunday, "11:59:59")).open();
            boolean naAbertura = statusAt(at(sunday, "12:00")).open();
            boolean ultimoSegundo = statusAt(at(sunday, "17:59:59")).open();
            boolean noFechamento = statusAt(at(sunday, "18:00")).open();

            // Assert
            assertFalse(antesDeAbrir);
            assertTrue(naAbertura);
            assertTrue(ultimoSegundo);
            assertFalse(noFechamento);
        }

        @Test
        void deveManterAbertoPorVinteEQuatroHorasQuandoAberturaIgualFechamento() {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("06:00", "06:00"));

            // Act
            OperatingStatus sextaSeisHoras = statusAt(at(FRIDAY, "06:00"));
            OperatingStatus sabadoAntesDoFim = statusAt(at(SATURDAY, "05:59"));
            OperatingStatus sabadoNoFim = statusAt(at(SATURDAY, "06:00"));

            // Assert
            assertTrue(sextaSeisHoras.open());
            assertTrue(sabadoAntesDoFim.open());
            assertFalse(sabadoNoFim.open());
        }

        @Test
        void deveRetornarFechadoSemProximaAberturaQuandoNaoHouverHorarioConfigurado() {
            // Arrange (nenhum horário padrão nem exceção)

            // Act
            OperatingStatus status = statusAt(at(FRIDAY, "23:00"));

            // Assert
            assertFalse(status.open());
            assertNull(status.nextWindow());
        }
    }

    @Nested
    class ExcecaoPorData {

        @Test
        void deveSubstituirGradeRegularQuandoOverrideDeHorarioEspecialEstenderAMadrugada() {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00"));
            overrides.put(FRIDAY, DailySchedule.open(LocalTime.of(22, 0), LocalTime.of(5, 0),
                    ScheduleSource.OVERRIDE, "Especial DJ Areia"));

            // Act
            OperatingStatus aberto = statusAt(at(SATURDAY, "04:30"));
            OperatingStatus noFechamento = statusAt(at(SATURDAY, "05:00"));

            // Assert
            assertTrue(aberto.open());
            assertEquals(FRIDAY, aberto.operationalDate());
            assertEquals(ScheduleSource.OVERRIDE, aberto.currentWindow().source());
            assertEquals("Especial DJ Areia", aberto.currentWindow().reason());
            assertEquals(zdt(SATURDAY, "05:00"), aberto.currentWindow().closesAt());
            assertFalse(noFechamento.open());
        }

        @Test
        void deveRetornarFechadoQuandoOverrideDeFechamentoTotalPrevalecerSobreGradeNormalmenteAberta() {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00"));
            regular.put(DayOfWeek.SATURDAY, hours("22:00", "02:00"));
            overrides.put(FRIDAY, DailySchedule.closed(ScheduleSource.OVERRIDE, "Manutenção"));

            // Act
            OperatingStatus status = statusAt(at(FRIDAY, "23:00"));

            // Assert
            assertFalse(status.open());
            assertEquals(SATURDAY, status.nextWindow().operationalDate());
        }

        @Test
        void deveManterMadrugadaDaNoiteAnteriorAbertaQuandoOverrideFecharODiaSeguinte() {
            // Arrange
            regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00"));
            overrides.put(SATURDAY, DailySchedule.closed(ScheduleSource.OVERRIDE, "Evento privado"));

            // Act
            OperatingStatus status = statusAt(at(SATURDAY, "01:00"));

            // Assert
            assertTrue(status.open());
            assertEquals(FRIDAY, status.operationalDate());
        }

        @Test
        void deveAbrirQuandoOverrideCriarExpedienteEmDiaQueNormalmenteFecha() {
            // Arrange
            LocalDate monday = FRIDAY.plusDays(3);
            overrides.put(monday, DailySchedule.open(LocalTime.of(20, 0), LocalTime.of(1, 0),
                    ScheduleSource.OVERRIDE, "Véspera de feriado"));

            // Act
            OperatingStatus status = statusAt(at(monday.plusDays(1), "00:30"));

            // Assert
            assertTrue(status.open());
            assertEquals(monday, status.operationalDate());
        }
    }

    @Test
    void deveConsiderarOFusoDoEstabelecimentoQuandoInstanteVierEmUtc() {
        // Arrange
        regular.put(DayOfWeek.FRIDAY, hours("22:00", "02:00"));
        Instant umaEMeiaUtc = Instant.parse("2026-12-12T01:30:00Z"); // 22:30 de sexta em São Paulo (UTC-3)

        // Act
        OperatingStatus status = statusAt(umaEMeiaUtc);

        // Assert
        assertTrue(status.open());
        assertEquals(FRIDAY, status.operationalDate());
    }

    @Test
    void deveLancarExcecaoQuandoClosesNextDayForIncoerenteComOsHorarios() {
        // Arrange
        LocalTime abertura = LocalTime.of(22, 0);
        LocalTime fechamento = LocalTime.of(2, 0);

        // Act + Assert
        assertThrows(IllegalArgumentException.class,
                () -> new DailySchedule(abertura, fechamento, false, false, ScheduleSource.REGULAR, null));
    }
}
