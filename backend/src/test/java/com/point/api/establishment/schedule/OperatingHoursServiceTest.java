package com.point.api.establishment.schedule;

import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.EstablishmentHourOverride;
import com.point.api.establishment.domain.EstablishmentRegularHours;
import com.point.api.establishment.repository.HourOverrideRepository;
import com.point.api.establishment.repository.RegularHoursRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Serviço de horários com repositórios mockados: resolução de grade/exceção, lote, fusos e noite operacional. */
class OperatingHoursServiceTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate FRIDAY = LocalDate.of(2026, 12, 11);
    private static final LocalDate SATURDAY = FRIDAY.plusDays(1);
    private static final LocalDate SUNDAY = FRIDAY.plusDays(2);

    private final RegularHoursRepository regularRepository = mock(RegularHoursRepository.class);
    private final HourOverrideRepository overrideRepository = mock(HourOverrideRepository.class);
    private final OperatingHoursService service = new OperatingHoursService(regularRepository, overrideRepository);

    private final List<EstablishmentRegularHours> regular = new ArrayList<>();
    private final List<EstablishmentHourOverride> overrides = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(regularRepository.findByEstablishmentId(any())).thenAnswer(inv -> regular.stream()
                .filter(h -> h.getEstablishmentId().equals(inv.getArgument(0))).toList());
        when(regularRepository.findByEstablishmentIdIn(anyCollection())).thenAnswer(inv -> List.copyOf(regular));
        when(overrideRepository.findByEstablishmentIdAndOverrideDateBetween(any(), any(), any()))
                .thenAnswer(inv -> overrides.stream()
                        .filter(o -> o.getEstablishmentId().equals(inv.getArgument(0))).toList());
        when(overrideRepository.findByEstablishmentIdInAndOverrideDateBetween(anyCollection(), any(), any()))
                .thenAnswer(inv -> List.copyOf(overrides));
    }

    private static Establishment place(ZoneId zone) {
        Establishment e = mock(Establishment.class);
        when(e.getId()).thenReturn(UUID.randomUUID());
        when(e.getZoneId()).thenReturn(zone);
        return e;
    }

    private void weekly(Establishment e, int dayOfWeek, String open, String close) {
        regular.add(EstablishmentRegularHours.of(e.getId(), dayOfWeek, LocalTime.parse(open), LocalTime.parse(close), false));
    }

    private void everyDay(Establishment e, String open, String close) {
        for (int dow = 0; dow < 7; dow++) {
            weekly(e, dow, open, close);
        }
    }

    private static Instant at(LocalDate date, String time, ZoneId zone) {
        return LocalDateTime.of(date, LocalTime.parse(time)).atZone(zone).toInstant();
    }

    private static Instant at(LocalDate date, String time) {
        return at(date, time, SP);
    }

    @Test
    void diaZeroDaGradeEhDomingo() {
        Establishment bar = place(SP);
        weekly(bar, 0, "12:00", "18:00");

        assertThat(service.statusAt(bar, at(SUNDAY, "13:00")).open()).isTrue();
        assertThat(service.statusAt(bar, at(SATURDAY, "13:00")).open()).isFalse();
    }

    @Test
    void excecaoDaDataVenceAGradeSemanal() {
        Establishment bar = place(SP);
        weekly(bar, 5, "18:00", "23:00");
        UUID barId = bar.getId();
        EstablishmentHourOverride closed = mock(EstablishmentHourOverride.class);
        when(closed.getEstablishmentId()).thenReturn(barId);
        when(closed.getOverrideDate()).thenReturn(FRIDAY);
        when(closed.toDailySchedule()).thenReturn(DailySchedule.closed(ScheduleSource.OVERRIDE, "Privado"));
        overrides.add(closed);

        assertThat(service.statusAt(bar, at(FRIDAY, "19:00")).open()).isFalse();
    }

    @Test
    void loteEIndividualDaoOMesmoResultado() {
        Establishment bar = place(SP);
        weekly(bar, 5, "22:00", "02:00");
        weekly(bar, 6, "00:00", "04:00");

        for (Instant now : List.of(at(FRIDAY, "21:00"), at(FRIDAY, "23:00"), at(SATURDAY, "01:00"),
                at(SATURDAY, "03:00"), at(SATURDAY, "07:00"))) {
            assertThat(service.statusesAt(List.of(bar), now).get(bar.getId())).isEqualTo(service.statusAt(bar, now));
        }
    }

    @Test
    void loteCalculaCadaLocalNoProprioFusoComUmaConsultaPorTabela() {
        ZoneId manaus = ZoneId.of("America/Manaus");
        ZoneId tokyo = ZoneId.of("Asia/Tokyo");
        Establishment sp = place(SP);
        Establishment am = place(manaus);
        Establishment jp = place(tokyo);
        everyDay(sp, "20:00", "23:00");
        everyDay(am, "20:00", "23:00");
        everyDay(jp, "08:00", "12:00");

        // 20:30 de sexta em SP = 19:30 em Manaus = 08:30 de sábado em Tóquio.
        Map<UUID, OperatingStatus> result = service.statusesAt(List.of(sp, am, jp), at(FRIDAY, "20:30"));

        assertThat(result.get(sp.getId()).open()).isTrue();
        assertThat(result.get(am.getId()).open()).isFalse();
        assertThat(result.get(jp.getId()).open()).isTrue();
        assertThat(result.get(sp.getId()).operationalDate()).isEqualTo(FRIDAY);
        assertThat(result.get(jp.getId()).operationalDate()).isEqualTo(SATURDAY);
        verify(regularRepository).findByEstablishmentIdIn(anyCollection());
        verify(overrideRepository).findByEstablishmentIdInAndOverrideDateBetween(anyCollection(), any(), any());
    }

    @Test
    void sessaoQueComecaDepoisDaMeiaNoitePertenceANoiteAnteriorAbertaOuFechada() {
        Establishment bar = place(SP);
        weekly(bar, 6, "00:00", "04:00"); // linha de sábado

        OperatingStatus during = service.statusAt(bar, at(SATURDAY, "02:00"));
        OperatingStatus after = service.statusAt(bar, at(SATURDAY, "04:30"));

        assertThat(during.open()).isTrue();
        assertThat(during.operationalDate()).isEqualTo(FRIDAY);
        assertThat(after.open()).isFalse();
        assertThat(after.operationalDate()).isEqualTo(FRIDAY);
    }

    @Test
    void vinteEQuatroHorasViraANoiteSomenteAsSeis() {
        Establishment bar = place(SP);
        everyDay(bar, "00:00", "00:00");

        for (String time : List.of("00:00", "03:00", "05:59")) {
            OperatingStatus status = service.statusAt(bar, at(SATURDAY, time));
            assertThat(status.open()).isTrue();
            assertThat(status.operationalDate()).as(time).isEqualTo(FRIDAY);
        }
        assertThat(service.statusAt(bar, at(SATURDAY, "06:00")).operationalDate()).isEqualTo(SATURDAY);
        assertThat(service.statusAt(bar, at(SATURDAY, "23:59")).operationalDate()).isEqualTo(SATURDAY);
    }

    @Test
    void noiteOperacionalNuncaVoltaAtras() {
        Establishment bar = place(SP);
        everyDay(bar, "00:00", "04:00");

        LocalDate previous = LocalDate.MIN;
        for (Instant now = at(FRIDAY, "00:00"); now.isBefore(at(SUNDAY, "12:00")); now = now.plusSeconds(900)) {
            LocalDate night = service.statusAt(bar, now).operationalDate();
            assertThat(night).as("em %s", now.atZone(SP)).isAfterOrEqualTo(previous);
            previous = night;
        }
    }
}
