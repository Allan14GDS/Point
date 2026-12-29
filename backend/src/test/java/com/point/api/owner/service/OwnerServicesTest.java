package com.point.api.owner.service;

import com.point.api.common.error.ApiException;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.EstablishmentRegularHours;
import com.point.api.establishment.domain.SubscriptionStatus;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.repository.HourOverrideRepository;
import com.point.api.establishment.repository.RegularHoursRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.checkin.service.CheckinStatsService;
import com.point.api.event.repository.EventPromoRepository;
import com.point.api.owner.web.dto.OverrideRequest;
import com.point.api.owner.web.dto.ReplaceHoursRequest;
import com.point.api.owner.web.dto.ReplaceHoursRequest.DayHours;
import com.point.api.owner.web.dto.UpdateProfileRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Posse, validação de horários/exceções e de perfil (sem banco). */
class OwnerServicesTest {

    private static final UUID PLACE = UUID.randomUUID();
    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID STRANGER = UUID.randomUUID();
    // 12/12/2026 15:00Z = 12:00 em São Paulo.
    private static final Instant NOW = Instant.parse("2026-12-12T15:00:00Z");
    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    private final EstablishmentRepository establishments = mock(EstablishmentRepository.class);
    private final RegularHoursRepository regularHours = mock(RegularHoursRepository.class);
    private final HourOverrideRepository overrides = mock(HourOverrideRepository.class);
    private final OperatingHoursService hours = mock(OperatingHoursService.class);
    private final Establishment place = mock(Establishment.class);
    private OwnerAccess access;
    private OwnerHoursService hoursService;
    private OwnerEstablishmentService profileService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        access = new OwnerAccess(establishments);
        hoursService = new OwnerHoursService(access, regularHours, overrides, hours, clock);
        profileService = new OwnerEstablishmentService(access, establishments, hours, mock(CheckinStatsService.class),
                mock(EventPromoRepository.class), regularHours, clock);
        when(place.getId()).thenReturn(PLACE);
        when(place.getOwnerId()).thenReturn(OWNER);
        when(place.getZoneId()).thenReturn(SP);
        when(place.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
        when(place.getName()).thenReturn("Bar do Zé");
        when(place.getAddress()).thenReturn("Rua A, 1");
        when(place.getCategory()).thenReturn("BAR");
        when(place.getMenuUrl()).thenReturn("https://exemplo.com/menu");
        when(place.getDescription()).thenReturn("Antiga");
        when(place.getAmbienceTags()).thenReturn(List.of("agitado"));
        when(establishments.findById(PLACE)).thenReturn(Optional.of(place));
        when(hours.statusAt(any(), any())).thenReturn(OperatingStatus.closed(LocalDate.of(2026, 12, 12), null));
    }

    private static void assertApi(Runnable call, int status, String code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus().value()).isEqualTo(status);
            assertThat(ex.getCode()).isEqualTo(code);
        });
    }

    private static DayHours day(int dow, String open, String close) {
        return new DayHours(dow, false, LocalTime.parse(open), LocalTime.parse(close), null);
    }

    // --- posse -----------------------------------------------------------------------------------------------

    @Test
    void donoDeOutroLocalRecebe403ForbiddenELocalInexistenteRecebe404() {
        assertApi(() -> access.requireOwned(PLACE, STRANGER), 403, "FORBIDDEN");
        assertApi(() -> access.requireManageable(PLACE, STRANGER), 403, "FORBIDDEN");
        assertApi(() -> access.requireOwned(UUID.randomUUID(), OWNER), 404, "ESTABLISHMENT_NOT_FOUND");
        assertThat(access.requireOwned(PLACE, OWNER)).isSameAs(place);
    }

    @Test
    void assinaturaInativaPermiteLerMasNaoGerir() {
        for (SubscriptionStatus s : new SubscriptionStatus[] {SubscriptionStatus.PAST_DUE, SubscriptionStatus.CANCELED}) {
            when(place.getSubscriptionStatus()).thenReturn(s);

            assertThat(access.requireOwned(PLACE, OWNER)).isSameAs(place);
            assertApi(() -> access.requireManageable(PLACE, OWNER), 403, "SUBSCRIPTION_INACTIVE");
            // Posse tem prioridade: estranho não descobre o estado da assinatura.
            assertApi(() -> access.requireManageable(PLACE, STRANGER), 403, "FORBIDDEN");
        }
    }

    // --- grade semanal ---------------------------------------------------------------------------------------

    @Test
    void gradeValidaSubstituiTudoERespondeSetelinhasComClosesNextDayDerivado() {
        var response = hoursService.replaceHours(PLACE, OWNER, new ReplaceHoursRequest(List.of(
                day(5, "18:00", "02:00"), day(6, "10:00", "18:00"), new DayHours(0, true, null, null, null))));

        var order = inOrder(regularHours);
        order.verify(regularHours).deleteAllFor(PLACE);
        order.verify(regularHours).saveAll(any());
        assertThat(response.regularHours()).hasSize(7);
        assertThat(response.regularHours().get(5).closesNextDay()).isTrue();   // 18:00 -> 02:00
        assertThat(response.regularHours().get(6).closesNextDay()).isFalse();  // 10:00 -> 18:00
        assertThat(response.regularHours().get(0).closed()).isTrue();
        assertThat(response.regularHours().get(3).closed()).isTrue();          // dia ausente = fechado
    }

    @Test
    void gradeInvalidaNaoApagaNada() {
        assertApi(() -> hoursService.replaceHours(PLACE, OWNER, new ReplaceHoursRequest(
                List.of(day(1, "18:00", "22:00"), day(1, "10:00", "12:00")))), 400, "INVALID_HOURS");
        assertApi(() -> hoursService.replaceHours(PLACE, OWNER, new ReplaceHoursRequest(
                List.of(new DayHours(1, false, LocalTime.of(18, 0), null, null)))), 400, "INVALID_HOURS");
        // closesNextDay incoerente com os horários (18:00 -> 02:00 cruza a meia-noite).
        assertApi(() -> hoursService.replaceHours(PLACE, OWNER, new ReplaceHoursRequest(
                List.of(new DayHours(5, false, LocalTime.of(18, 0), LocalTime.of(2, 0), false)))), 400, "INVALID_HOURS");
        assertApi(() -> hoursService.replaceHours(PLACE, OWNER, new ReplaceHoursRequest(
                List.of(new DayHours(2, false, LocalTime.of(10, 0), LocalTime.of(18, 0), true)))), 400, "INVALID_HOURS");
        verify(regularHours, never()).deleteAllFor(any());
        verify(regularHours, never()).saveAll(any());
    }

    @Test
    void vinteEQuatroHorasEhValido() {
        var response = hoursService.replaceHours(PLACE, OWNER, new ReplaceHoursRequest(
                List.of(new DayHours(1, false, LocalTime.of(6, 0), LocalTime.of(6, 0), true))));

        assertThat(response.regularHours().get(1).closesNextDay()).isTrue();
    }

    // --- exceções --------------------------------------------------------------------------------------------

    @Test
    void excecaoAceitaFechadoOuHorarioEspecialENormalizaMotivo() {
        LocalDate date = LocalDate.of(2026, 12, 18);

        var special = hoursService.upsertOverride(PLACE, OWNER,
                new OverrideRequest(date, false, LocalTime.of(22, 0), LocalTime.of(5, 0), "  Especial DJ Areia "));
        assertThat(special.override().closesNextDay()).isTrue();
        assertThat(special.override().reason()).isEqualTo("Especial DJ Areia");
        assertThat(special.updated()).isFalse();

        when(overrides.existsByEstablishmentIdAndOverrideDate(PLACE, date)).thenReturn(true);
        var closed = hoursService.upsertOverride(PLACE, OWNER,
                new OverrideRequest(date, true, LocalTime.of(10, 0), LocalTime.of(11, 0), " "));
        assertThat(closed.updated()).isTrue();
        assertThat(closed.override().openTime()).isNull(); // fechado ignora horários
        assertThat(closed.override().reason()).isNull();
        verify(overrides).upsert(any(), eq(PLACE), eq(date), eq(null), eq(null), eq(false), eq(true), eq(null), any());
    }

    @Test
    void excecaoRecusaDataForaDaJanelaEHorarioIncompleto() {
        // "Hoje" em São Paulo é 12/12: aceita de 11/12 até 366 dias à frente.
        assertApi(() -> hoursService.upsertOverride(PLACE, OWNER,
                new OverrideRequest(LocalDate.of(2026, 12, 10), true, null, null, null)), 400, "INVALID_DATE");
        assertApi(() -> hoursService.upsertOverride(PLACE, OWNER,
                new OverrideRequest(LocalDate.of(2028, 1, 1), true, null, null, null)), 400, "INVALID_DATE");
        assertApi(() -> hoursService.upsertOverride(PLACE, OWNER,
                new OverrideRequest(LocalDate.of(2026, 12, 18), false, LocalTime.of(22, 0), null, null)), 400, "INVALID_HOURS");
        assertThat(hoursService.upsertOverride(PLACE, OWNER,
                new OverrideRequest(LocalDate.of(2026, 12, 11), true, null, null, null)).override().closed()).isTrue();
        verify(overrides, never()).upsert(any(), any(), eq(LocalDate.of(2026, 12, 10)), any(), any(), anyBoolean(),
                anyBoolean(), any(), any());
    }

    @Test
    void estranhoNaoAlteraHorariosNemExcecoes() {
        assertApi(() -> hoursService.replaceHours(PLACE, STRANGER, new ReplaceHoursRequest(List.of())), 403, "FORBIDDEN");
        assertApi(() -> hoursService.upsertOverride(PLACE, STRANGER,
                new OverrideRequest(LocalDate.of(2026, 12, 18), true, null, null, null)), 403, "FORBIDDEN");
        assertApi(() -> hoursService.deleteOverride(PLACE, STRANGER, LocalDate.of(2026, 12, 18)), 403, "FORBIDDEN");
        verify(regularHours, never()).deleteAllFor(any());
        verify(overrides, never()).deleteByDate(any(), any());
    }

    // --- perfil ----------------------------------------------------------------------------------------------

    private static UpdateProfileRequest patch(String name, String description, String neighborhood, String address,
                                              String menuUrl, String instagram, List<String> ambience, String category,
                                              String timezone) {
        return new UpdateProfileRequest(name, description, neighborhood, address, menuUrl, instagram, ambience, category, timezone);
    }

    @Test
    void patchParcialMantemOQueNaoFoiEnviadoELimpaOpcionaisVazios() {
        profileService.updateProfile(PLACE, OWNER,
                patch("  Novo Nome ", null, "Boa Viagem", null, "", "@bardoze", List.of("Intimista", "intimista"), "lounge",
                        "America/Recife"));

        ArgumentCaptor<List<String>> ambience = ArgumentCaptor.captor();
        verify(place).updateProfile(eq("Novo Nome"), eq("Antiga"), eq("Boa Viagem"), eq("Rua A, 1"), eq(null),
                eq("bardoze"), ambience.capture(), eq("LOUNGE"), eq("America/Recife"), eq(NOW));
        assertThat(ambience.getValue()).containsExactly("intimista");
    }

    @Test
    void patchRecusaValoresInvalidosSemSalvar() {
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, null, null, null, null, "+03:00")), 400, "INVALID_TIMEZONE");
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, null, null, null, null, "BRT")), 400, "INVALID_TIMEZONE");
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, null, null, null, null, "Foo/Bar")), 400, "INVALID_TIMEZONE");
        // Offsets Etc/* e apelidos legados não são fusos de região/cidade.
        for (String tz : List.of("Etc/GMT+3", "Etc/UTC", "US/Pacific", "Brazil/East")) {
            assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, null, null, null, null, tz)), 400, "INVALID_TIMEZONE");
        }
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, null, null, null, "CASSINO", null)), 400, "INVALID_CATEGORY");
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, null, null, List.of("bombando"), null, null)), 400, "INVALID_AMBIENCE_TAG");
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, "javascript:alert(1)", null, null, null, null)), 400, "INVALID_URL");
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, "ftp://x.com/a", null, null, null, null)), 400, "INVALID_URL");
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, null, null, "com espaço", null, null, null)), 400, "INVALID_INSTAGRAM");
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch("   ", null, null, null, null, null, null, null, null)), 400, "INVALID_NAME");
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch(null, null, null, "  ", null, null, null, null, null)), 400, "INVALID_ADDRESS");
        verify(place, never()).updateProfile(any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void estranhoEAssinaturaInativaNaoEditamPerfil() {
        assertApi(() -> profileService.updateProfile(PLACE, STRANGER, patch("X", null, null, null, null, null, null, null, null)), 403, "FORBIDDEN");
        when(place.getSubscriptionStatus()).thenReturn(SubscriptionStatus.CANCELED);
        assertApi(() -> profileService.updateProfile(PLACE, OWNER, patch("X", null, null, null, null, null, null, null, null)), 403, "SUBSCRIPTION_INACTIVE");
        verify(place, never()).updateProfile(any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        assertThat(EstablishmentRegularHours.of(PLACE, 1, LocalTime.of(10, 0), LocalTime.of(2, 0), false).isClosesNextDay()).isTrue();
    }
}
