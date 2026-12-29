package com.point.api.checkin.service;

import com.point.api.checkin.domain.Checkin;
import com.point.api.checkin.repository.CheckinRepository;
import com.point.api.checkin.web.dto.CheckinResponse;
import com.point.api.common.error.ApiException;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.SubscriptionStatus;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.establishment.schedule.OperatingWindow;
import com.point.api.establishment.schedule.ScheduleSource;
import com.point.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CheckinServiceTest {

    private static final UUID PLACE = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final LocalDate FRIDAY = LocalDate.of(2026, 12, 11);
    private static final Instant NOW = Instant.parse("2026-12-12T04:30:00Z"); // 01:30 de sábado em SP

    private final EstablishmentRepository establishments = mock(EstablishmentRepository.class);
    private final OperatingHoursService hours = mock(OperatingHoursService.class);
    private final CheckinRepository checkins = mock(CheckinRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final Establishment place = mock(Establishment.class);
    private CheckinService service;

    @BeforeEach
    void setUp() {
        service = new CheckinService(establishments, hours, checkins, users, Clock.fixed(NOW, ZoneOffset.UTC));
        when(place.getName()).thenReturn("Bar do Zé");
        when(place.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
        when(establishments.findById(PLACE)).thenReturn(Optional.of(place));
        when(users.existsById(USER)).thenReturn(true);
        when(checkins.saveAndFlush(any(Checkin.class))).thenAnswer(inv -> inv.getArgument(0));
        when(checkins.countByEstablishmentIdAndOperationalDate(eq(PLACE), any())).thenReturn(3L);
    }

    private void openSince(LocalDate night) {
        ZoneId sp = ZoneId.of("America/Sao_Paulo");
        OperatingWindow window = new OperatingWindow(night, ZonedDateTime.of(night, LocalTime.of(22, 0), sp),
                ZonedDateTime.of(night.plusDays(1), LocalTime.of(5, 0), sp), ScheduleSource.REGULAR, null);
        when(hours.statusAt(eq(place), any())).thenReturn(OperatingStatus.openIn(window, night));
    }

    @Test
    void criaCheckinNaNoiteOperacionalDaMadrugadaEDevolveContagem() {
        openSince(FRIDAY); // 01:30 de sábado ainda é a noite de sexta

        CheckinResponse response = service.checkIn(PLACE, USER, false, null, null);

        ArgumentCaptor<Checkin> saved = ArgumentCaptor.forClass(Checkin.class);
        verify(checkins).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getOperationalDate()).isEqualTo(FRIDAY);
        assertThat(saved.getValue().getUserId()).isEqualTo(USER);
        assertThat(saved.getValue().isAnonymous()).isFalse();
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(response.operationalDate()).isEqualTo(FRIDAY);
        assertThat(response.count()).isEqualTo(3);
    }

    @Test
    void guardaVibeNormalizadaELegendaSemEspacos() {
        openSince(FRIDAY);

        CheckinResponse r = service.checkIn(PLACE, USER, false,
                java.util.Arrays.asList("Animado", " dj ", "animado", "", null), "  casa cheia!  ");

        assertThat(r.vibeTags()).containsExactly("animado", "dj");
        assertThat(r.caption()).isEqualTo("casa cheia!");
    }

    @Test
    void legendaEmBrancoViraNulaESemVibeFicaListaVazia() {
        openSince(FRIDAY);

        CheckinResponse r = service.checkIn(PLACE, USER, false, null, "   ");

        assertThat(r.caption()).isNull();
        assertThat(r.vibeTags()).isEmpty();
    }

    @Test
    void recusaTagForaDoVocabularioMaisDeTresTagsELegendaLonga() {
        openSince(FRIDAY);

        assertThatThrownBy(() -> service.checkIn(PLACE, USER, false, java.util.List.of("bombando"), null))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus().value()).isEqualTo(400);
                    assertThat(ex.getCode()).isEqualTo("INVALID_VIBE_TAG");
                });
        assertThatThrownBy(() -> service.checkIn(PLACE, USER, false,
                java.util.List.of("animado", "lotado", "dj", "fila"), null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo("TOO_MANY_VIBE_TAGS"));
        assertThatThrownBy(() -> service.checkIn(PLACE, USER, false, null, "x".repeat(281)))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo("CAPTION_TOO_LONG"));
        verify(checkins, never()).saveAndFlush(any());
    }

    @Test
    void checkinAnonimoEhGravadoComoAnonimo() {
        openSince(FRIDAY);

        assertThat(service.checkIn(PLACE, USER, true, null, null).anonymous()).isTrue();
    }

    @Test
    void segundoCheckinNaMesmaNoiteViraConflitoSemTentarGravar() {
        openSince(FRIDAY);
        when(checkins.findByUserIdAndEstablishmentIdAndOperationalDate(USER, PLACE, FRIDAY))
                .thenReturn(Optional.of(mock(Checkin.class)));

        assertThatThrownBy(() -> service.checkIn(PLACE, USER, false, null, null)).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus().value()).isEqualTo(409);
            assertThat(ex.getCode()).isEqualTo("ALREADY_CHECKED_IN");
        });
        verify(checkins, never()).saveAndFlush(any());
    }

    @Test
    void corridaEntreRequisicoesTraduzAConstraintDoBanco() {
        openSince(FRIDAY);
        when(checkins.saveAndFlush(any(Checkin.class))).thenThrow(new DataIntegrityViolationException("uq_checkins_user_place_night"));

        assertThatThrownBy(() -> service.checkIn(PLACE, USER, false, null, null)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("ALREADY_CHECKED_IN"));
    }

    @Test
    void outraViolacaoDeIntegridadeNaoViraAlreadyCheckedIn() {
        openSince(FRIDAY);
        DataIntegrityViolationException other = new DataIntegrityViolationException("fk_checkins_user");
        when(checkins.saveAndFlush(any(Checkin.class))).thenThrow(other);

        assertThatThrownBy(() -> service.checkIn(PLACE, USER, false, null, null)).isSameAs(other);
    }

    @Test
    void localFechadoBloqueiaCheckin() {
        when(hours.statusAt(eq(place), any())).thenReturn(OperatingStatus.closed(FRIDAY, null));

        assertThatThrownBy(() -> service.checkIn(PLACE, USER, false, null, null)).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus().value()).isEqualTo(403);
            assertThat(ex.getCode()).isEqualTo("ESTABLISHMENT_CLOSED");
        });
        verify(checkins, never()).saveAndFlush(any());
    }

    @Test
    void assinaturaInativaBloqueiaCheckin() {
        when(place.getSubscriptionStatus()).thenReturn(SubscriptionStatus.CANCELED);

        assertThatThrownBy(() -> service.checkIn(PLACE, USER, false, null, null)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("SUBSCRIPTION_INACTIVE"));
        verify(checkins, never()).saveAndFlush(any());
    }

    @Test
    void trialPodeFazerCheckin() {
        when(place.getSubscriptionStatus()).thenReturn(SubscriptionStatus.TRIAL);
        openSince(FRIDAY);

        assertThat(service.checkIn(PLACE, USER, false, null, null).count()).isEqualTo(3);
    }
}
