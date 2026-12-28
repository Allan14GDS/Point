package com.point.api.event.service;

import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.event.domain.AgendaWindow;
import com.point.api.event.domain.EventPromo;
import com.point.api.event.domain.EventRsvp;
import com.point.api.event.domain.EventType;
import com.point.api.event.domain.RsvpStatus;
import com.point.api.event.repository.EventPromoRepository;
import com.point.api.event.repository.EventRsvpRepository;
import com.point.api.event.repository.RsvpCount;
import com.point.api.event.web.dto.CityEventResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CityAgendaServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T18:00:00Z");
    private static final UUID USER = UUID.randomUUID();

    private final EventPromoRepository events = mock(EventPromoRepository.class);
    private final EstablishmentRepository establishments = mock(EstablishmentRepository.class);
    private final EventRsvpRepository rsvps = mock(EventRsvpRepository.class);
    private CityAgendaService service;

    @BeforeEach
    void setUp() {
        service = new CityAgendaService(events, establishments, rsvps, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private Establishment place(UUID id, String name) {
        Establishment e = mock(Establishment.class);
        when(e.getId()).thenReturn(id);
        when(e.getName()).thenReturn(name);
        when(e.getCategory()).thenReturn("BAR");
        when(e.getNeighborhood()).thenReturn("Praia do Morro");
        when(e.getCity()).thenReturn("Guarapari");
        when(e.getZoneId()).thenReturn(ZoneId.of("America/Sao_Paulo"));
        return e;
    }

    private EventPromo event(UUID id, UUID place, String title) {
        EventPromo e = mock(EventPromo.class);
        when(e.getId()).thenReturn(id);
        when(e.getEstablishmentId()).thenReturn(place);
        when(e.getTitle()).thenReturn(title);
        when(e.getType()).thenReturn(EventType.EVENT);
        when(e.getStartsAt()).thenReturn(NOW.plusSeconds(3600));
        return e;
    }

    @Test
    void montaAPaginaEmLoteSemConsultarPorEvento() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        UUID e1 = UUID.randomUUID();
        UUID e2 = UUID.randomUUID();
        UUID e3 = UUID.randomUUID();
        when(events.findAgendaIds(any(), any(), eq("TODAY"), isNull(), eq(21), eq(0L))).thenReturn(List.of(e1, e2, e3));
        List<EventPromo> found = List.of(event(e1, p1, "A"), event(e2, p2, "B"), event(e3, p1, "C"));
        List<Establishment> locais = List.of(place(p1, "Bar da Praia"), place(p2, "Bistrô da Orla"));
        when(events.findAllById(List.of(e1, e2, e3))).thenReturn(found);
        when(establishments.findAllById(anyCollection())).thenReturn(locais);
        when(rsvps.countByEvents(List.of(e1, e2, e3))).thenReturn(List.of(
                new RsvpCount(e1, RsvpStatus.INTERESTED, 2), new RsvpCount(e1, RsvpStatus.CONFIRMED, 5)));
        EventRsvp mine = mock(EventRsvp.class);
        when(mine.getEventId()).thenReturn(e2);
        when(mine.getStatus()).thenReturn(RsvpStatus.CONFIRMED);
        when(rsvps.findByUserIdAndEventIdIn(eq(USER), any())).thenReturn(List.of(mine));

        PageResponse<CityEventResponse> page = service.list("today", null, USER, null, null);

        assertThat(page.items()).extracting(CityEventResponse::title).containsExactly("A", "B", "C");
        assertThat(page.items().get(0).establishmentName()).isEqualTo("Bar da Praia");
        assertThat(page.items().get(1).establishmentName()).isEqualTo("Bistrô da Orla");
        assertThat(page.items().get(0).interestedCount()).isEqualTo(2);
        assertThat(page.items().get(0).confirmedCount()).isEqualTo(5);
        assertThat(page.items().get(1).myRsvpStatus()).isEqualTo(RsvpStatus.CONFIRMED);
        assertThat(page.items().get(0).myRsvpStatus()).isNull();
        assertThat(page.items().get(0).startsAt().getOffset().getTotalSeconds()).isEqualTo(-3 * 3600);
        assertThat(page.hasNext()).isFalse();
        // Uma consulta de cada, não importa quantos eventos: sem N+1.
        verify(events, times(1)).findAllById(any());
        verify(establishments, times(1)).findAllById(anyCollection());
        verify(rsvps, times(1)).countByEvents(any());
        verify(rsvps, times(1)).findByUserIdAndEventIdIn(any(), any());
    }

    @Test
    void visitanteNaoConsultaMeuRsvpEUmaLinhaAMaisIndicaProximaPagina() {
        UUID p = UUID.randomUUID();
        UUID e1 = UUID.randomUUID();
        UUID e2 = UUID.randomUUID();
        when(events.findAgendaIds(any(), any(), eq("ALL"), eq("PROMO"), eq(2), eq(0L))).thenReturn(List.of(e1, e2));
        List<EventPromo> found = List.of(event(e1, p, "A"));
        List<Establishment> locais = List.of(place(p, "Bar"));
        when(events.findAllById(List.of(e1))).thenReturn(found);
        when(establishments.findAllById(anyCollection())).thenReturn(locais);

        PageResponse<CityEventResponse> page = service.list(null, "promo", null, 0, 1);

        assertThat(page.items()).hasSize(1);
        assertThat(page.hasNext()).isTrue();
        verify(rsvps, never()).findByUserIdAndEventIdIn(any(), any());
    }

    @Test
    void paginaVaziaNaoConsultaMaisNada() {
        when(events.findAgendaIds(any(), any(), any(), any(), anyInt(), anyLong())).thenReturn(List.of());
        assertThat(service.list("WEEKEND", null, null, 3, 10).items()).isEmpty();
        verify(events, never()).findAllById(any());
        verify(establishments, never()).findAllById(any());
    }

    @Test
    void janelaETipoInvalidosViram400() {
        assertThatThrownBy(() -> service.list("AMANHA", null, null, null, null)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("INVALID_WINDOW"));
        assertThatThrownBy(() -> service.list(null, "FESTA", null, null, null)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("INVALID_TYPE"));
        assertThat(CityAgendaService.parseWindow("  ")).isEqualTo(AgendaWindow.ALL);
        assertThat(CityAgendaService.parseWindow("weekend")).isEqualTo(AgendaWindow.WEEKEND);
    }
}
