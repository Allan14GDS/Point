package com.point.api.event.service;

import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.SubscriptionStatus;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.event.domain.EventPromo;
import com.point.api.event.domain.EventRsvp;
import com.point.api.event.domain.EventType;
import com.point.api.event.domain.RsvpStatus;
import com.point.api.event.repository.EventPromoRepository;
import com.point.api.event.repository.EventRsvpRepository;
import com.point.api.event.repository.RsvpCount;
import com.point.api.event.web.dto.EventResponse;
import com.point.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.SliceImpl;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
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

class EventServiceTest {

    private static final UUID PLACE = UUID.randomUUID();
    private static final UUID EVENT = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-12T01:00:00Z");

    private final EstablishmentRepository establishments = mock(EstablishmentRepository.class);
    private final EventPromoRepository events = mock(EventPromoRepository.class);
    private final EventRsvpRepository rsvps = mock(EventRsvpRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final Establishment place = mock(Establishment.class);
    private final EventPromo event = mock(EventPromo.class);
    private EventService service;

    @BeforeEach
    void setUp() {
        service = new EventService(establishments, events, rsvps, users, Clock.fixed(NOW, ZoneOffset.UTC));
        when(place.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
        when(place.getZoneId()).thenReturn(ZoneId.of("America/Recife"));
        when(establishments.findById(PLACE)).thenReturn(Optional.of(place));
        when(event.getId()).thenReturn(EVENT);
        when(event.getTitle()).thenReturn("Banda ao vivo");
        when(event.getType()).thenReturn(EventType.LINEUP);
        when(event.getStartsAt()).thenReturn(NOW.plusSeconds(3600));
        when(event.isCurrent(any())).thenReturn(true);
        when(events.findByIdAndEstablishmentId(EVENT, PLACE)).thenReturn(Optional.of(event));
        when(users.existsById(USER)).thenReturn(true);
    }

    private void assertApi(Runnable call, int status, String code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus().value()).isEqualTo(status);
            assertThat(ex.getCode()).isEqualTo(code);
        });
    }

    @Test
    void rsvpGravaPorUpsertEDevolveContadoresEMeuStatus() {
        EventRsvp mine = mock(EventRsvp.class);
        when(mine.getEventId()).thenReturn(EVENT);
        when(mine.getStatus()).thenReturn(RsvpStatus.CONFIRMED);
        when(rsvps.findByUserIdAndEventIdIn(eq(USER), any())).thenReturn(List.of(mine));
        when(rsvps.countByEvents(any())).thenReturn(List.of(
                new RsvpCount(EVENT, RsvpStatus.INTERESTED, 4), new RsvpCount(EVENT, RsvpStatus.CONFIRMED, 2)));

        EventResponse response = service.rsvp(PLACE, EVENT, USER, RsvpStatus.CONFIRMED);

        verify(rsvps).upsert(any(UUID.class), eq(EVENT), eq(USER), eq("CONFIRMED"), eq(NOW));
        assertThat(response.interestedCount()).isEqualTo(4);
        assertThat(response.confirmedCount()).isEqualTo(2);
        assertThat(response.myRsvpStatus()).isEqualTo(RsvpStatus.CONFIRMED);
        // Horário no fuso do local (Recife, -03:00).
        assertThat(response.startsAt().getOffset().getTotalSeconds()).isEqualTo(-3 * 3600);
    }

    @Test
    void eventoDeOutroEstabelecimentoNaoExiste() {
        UUID other = UUID.randomUUID();
        when(events.findByIdAndEstablishmentId(other, PLACE)).thenReturn(Optional.empty());

        assertApi(() -> service.rsvp(PLACE, other, USER, RsvpStatus.INTERESTED), 404, "EVENT_NOT_FOUND");
        assertApi(() -> service.removeRsvp(PLACE, other, USER), 404, "EVENT_NOT_FOUND");
        verify(rsvps, never()).upsert(any(), any(), any(), any(), any());
        verify(rsvps, never()).deleteRsvp(any(), any());
    }

    @Test
    void assinaturaInativaBloqueiaListagemRsvpERemocao() {
        for (SubscriptionStatus inactive : new SubscriptionStatus[] {SubscriptionStatus.PAST_DUE, SubscriptionStatus.CANCELED}) {
            when(place.getSubscriptionStatus()).thenReturn(inactive);

            assertApi(() -> service.list(PLACE, null, null, null), 403, "SUBSCRIPTION_INACTIVE");
            assertApi(() -> service.rsvp(PLACE, EVENT, USER, RsvpStatus.CONFIRMED), 403, "SUBSCRIPTION_INACTIVE");
            assertApi(() -> service.removeRsvp(PLACE, EVENT, USER), 403, "SUBSCRIPTION_INACTIVE");
        }
        verify(rsvps, never()).upsert(any(), any(), any(), any(), any());
        verify(rsvps, never()).deleteRsvp(any(), any());
    }

    @Test
    void eventoEncerradoNaoAceitaRsvpMasAceitaRemocao() {
        when(event.isCurrent(any())).thenReturn(false);

        assertApi(() -> service.rsvp(PLACE, EVENT, USER, RsvpStatus.CONFIRMED), 409, "EVENT_ENDED");
        verify(rsvps, never()).upsert(any(), any(), any(), any(), any());

        service.removeRsvp(PLACE, EVENT, USER);
        verify(rsvps).deleteRsvp(EVENT, USER);
    }

    @Test
    void usuarioDoTokenInexistenteViraUnauthorized() {
        when(users.existsById(USER)).thenReturn(false);

        assertApi(() -> service.rsvp(PLACE, EVENT, USER, RsvpStatus.CONFIRMED), 401, "USER_NOT_FOUND");
        verify(rsvps, never()).upsert(any(), any(), any(), any(), any());
    }

    @Test
    void listagemDeVisitanteNaoConsultaRsvpDoUsuarioEPaginaVaziaNaoConsultaNada() {
        when(events.findCurrent(eq(PLACE), any(), any(), any())).thenReturn(new SliceImpl<>(List.of(event)));
        when(rsvps.countByEvents(any())).thenReturn(List.of());

        PageResponse<EventResponse> page = service.list(PLACE, null, 0, 10);

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().getFirst().myRsvpStatus()).isNull();
        assertThat(page.items().getFirst().interestedCount()).isZero();
        verify(rsvps, never()).findByUserIdAndEventIdIn(any(), any());

        when(events.findCurrent(eq(PLACE), any(), any(), any())).thenReturn(new SliceImpl<>(List.of()));
        assertThat(service.list(PLACE, USER, 0, 10).items()).isEmpty();
    }
}
