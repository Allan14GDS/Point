package com.point.api.event.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Agenda da cidade ({@code GET /api/events}) contra PostgreSQL real, com relógio controlado: janelas HOJE/AMANHÃ/
 * FIM DE SEMANA no fuso de cada estabelecimento, vigência, assinatura e filtro por tipo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class CityAgendaIntegrationTest {

    /** Relógio que o teste move: quarta 16/12/2026 15:00 em São Paulo (18:00Z), ou domingo 20/12 15:00. */
    static class MutableClock extends Clock {
        volatile Instant now = Instant.parse("2026-12-16T18:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private MutableClock clock;

    private UUID owner;
    private UUID praia;
    private UUID manaus;

    @BeforeEach
    void setUp() {
        clock.now = Instant.parse("2026-12-16T18:00:00Z");
        jdbc.update("TRUNCATE event_rsvps, events_and_promos, checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        owner = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, name, username, email, password_hash, role) VALUES (?, 'Dona', 'dona', 'dona@exemplo.com', 'x', 'ESTABLISHMENT_OWNER')", owner);
        praia = place("bar-da-praia", "America/Sao_Paulo", "ACTIVE");
        manaus = place("bar-de-manaus", "America/Manaus", "ACTIVE");
    }

    private UUID place(String slug, String zone, String subscription) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, neighborhood, city, state,
                    latitude, longitude, timezone, subscription_status)
                VALUES (?, ?, ?, ?, 'BAR', 2, 'Rua A, 1', 'Praia do Morro', 'Guarapari', 'ES', -20.67, -40.49, ?, ?)""",
                id, owner, slug, slug, zone, subscription);
        return id;
    }

    private void event(UUID place, String title, String type, String startsAt, String endsAt) {
        jdbc.update("""
                INSERT INTO events_and_promos (id, establishment_id, title, type, starts_at, ends_at)
                VALUES (?, ?, ?, ?, ?::timestamptz, ?::timestamptz)""",
                UUID.randomUUID(), place, title, type, startsAt, endsAt);
    }

    private void agendaFixture() {
        event(praia, "Já terminou", "EVENT", "2026-12-16T13:00:00Z", "2026-12-16T15:00:00Z");      // qua 10-12h SP: fora
        event(praia, "Sem fim antigo", "PROMO", "2026-12-16T09:00:00Z", null);                      // +6h presumidas: acabou
        event(praia, "Virou ontem", "EVENT", "2026-12-16T02:00:00Z", "2026-12-16T19:00:00Z");      // ter 23h -> qua 16h: rolando
        event(praia, "Sem fim recente", "PROMO", "2026-12-16T16:00:00Z", null);                     // qua 13h, até 19h: rolando
        event(praia, "Em andamento", "LINEUP", "2026-12-16T17:00:00Z", "2026-12-16T20:00:00Z");
        event(praia, "Hoje 21h", "EVENT", "2026-12-17T00:00:00Z", "2026-12-17T03:00:00Z");         // qua 21h SP
        event(praia, "Quinta 00h30 em SP", "EVENT", "2026-12-17T03:30:00Z", "2026-12-17T07:00:00Z");
        event(manaus, "Mesmo instante em Manaus", "EVENT", "2026-12-17T03:30:00Z", "2026-12-17T07:00:00Z"); // qua 23h30 local
        event(praia, "Amanhã 20h", "LINEUP", "2026-12-17T23:00:00Z", "2026-12-18T02:00:00Z");
        event(praia, "Sexta 22h", "EVENT", "2026-12-19T01:00:00Z", "2026-12-19T05:00:00Z");
        event(praia, "Feira cultural", "EVENT", "2026-12-19T13:00:00Z", "2026-12-19T20:00:00Z");    // sáb 10h
        event(praia, "Tarde de Jazz", "LINEUP", "2026-12-20T18:00:00Z", "2026-12-20T21:00:00Z");    // dom 15h
        event(praia, "Segunda 20h", "EVENT", "2026-12-21T23:00:00Z", "2026-12-22T02:00:00Z");
        for (String status : List.of("PAST_DUE", "CANCELED")) {
            UUID vencido = place("vencido-" + status.toLowerCase().replace('_', '-'), "America/Sao_Paulo", status);
            event(vencido, "Evento de " + status, "EVENT", "2026-12-16T17:00:00Z", "2026-12-16T22:00:00Z");
        }
    }

    private List<String> titles(String query) throws Exception {
        String body = mvc.perform(get("/api/events" + query)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> out = new ArrayList<>();
        for (JsonNode n : json.readTree(body).get("items")) {
            out.add(n.get("title").asText());
        }
        return out;
    }

    @Test
    void listaTudoQueEstaVigenteEmOrdemCronologicaSemEstabelecimentosInativos() throws Exception {
        agendaFixture();

        // Público (sem token), vigentes de ACTIVE/TRIAL, cronológico; PAST_DUE/CANCELED, encerrados e "sem fim" velhos fora.
        // Empate de horário (mesmo instante) entre SP e Manaus: ordem por id, então comparo sem ordem.
        List<String> all = titles("");
        assertThat(all).containsExactlyInAnyOrder("Virou ontem", "Sem fim recente", "Em andamento", "Hoje 21h",
                "Quinta 00h30 em SP", "Mesmo instante em Manaus", "Amanhã 20h", "Sexta 22h", "Feira cultural",
                "Tarde de Jazz", "Segunda 20h");
        assertThat(all.subList(0, 4)).containsExactly("Virou ontem", "Sem fim recente", "Em andamento", "Hoje 21h");
        assertThat(all.getLast()).isEqualTo("Segunda 20h");
        assertThat(titles("?window=ALL")).hasSameSizeAs(all);
    }

    @Test
    void janelaHojeIncluiOQueJaEstaRolandoEUsaOFusoDeCadaLocal() throws Exception {
        agendaFixture();

        // "Mesmo instante em Manaus" é quarta 23h30 lá (hoje); em SP o mesmo instante já é quinta 00h30 (amanhã).
        assertThat(titles("?window=TODAY")).containsExactlyInAnyOrder("Virou ontem", "Sem fim recente", "Em andamento",
                "Hoje 21h", "Mesmo instante em Manaus");
        assertThat(titles("?window=TOMORROW")).containsExactlyInAnyOrder("Quinta 00h30 em SP", "Amanhã 20h");
    }

    @Test
    void janelaFimDeSemanaSoTemSabadoEDomingoDaquelaSemana() throws Exception {
        agendaFixture();

        assertThat(titles("?window=WEEKEND")).containsExactly("Feira cultural", "Tarde de Jazz");
        assertThat(titles("?window=weekend&type=LINEUP")).containsExactly("Tarde de Jazz");
    }

    @Test
    void noDomingoOFimDeSemanaCorrenteIncluiOQueComecouNoSabadoEAindaRola() throws Exception {
        clock.now = Instant.parse("2026-12-20T18:00:00Z"); // domingo 15h em SP
        event(praia, "Festival de dois dias", "EVENT", "2026-12-19T13:00:00Z", "2026-12-21T01:00:00Z"); // sáb 10h -> dom 22h
        event(praia, "Jazz rolando", "LINEUP", "2026-12-20T17:00:00Z", "2026-12-20T21:00:00Z");
        event(praia, "Sábado que já acabou", "EVENT", "2026-12-19T22:00:00Z", "2026-12-20T02:00:00Z");
        event(praia, "Segunda 20h", "EVENT", "2026-12-21T23:00:00Z", "2026-12-22T02:00:00Z");

        assertThat(titles("?window=WEEKEND")).containsExactly("Festival de dois dias", "Jazz rolando");
        assertThat(titles("?window=TODAY")).containsExactly("Festival de dois dias", "Jazz rolando");
        assertThat(titles("?window=TOMORROW")).containsExactly("Segunda 20h");
    }

    @Test
    void filtraPorTipoPaginaEValidaOsParametros() throws Exception {
        agendaFixture();

        assertThat(titles("?type=PROMO")).containsExactly("Sem fim recente");
        assertThat(titles("?window=TODAY&type=lineup")).containsExactly("Em andamento");

        mvc.perform(get("/api/events").param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get("/api/events").param("size", "5").param("page", "2"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));

        mvc.perform(get("/api/events").param("window", "SEMANA"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_WINDOW"));
        mvc.perform(get("/api/events").param("type", "FESTA"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TYPE"));
    }

    @Test
    void itemTrazOResumoDoLocalEOHorarioNoFusoDele() throws Exception {
        event(manaus, "Show", "EVENT", "2026-12-17T03:30:00Z", "2026-12-17T07:00:00Z");

        mvc.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].establishmentId").value(manaus.toString()))
                .andExpect(jsonPath("$.items[0].establishmentName").value("bar-de-manaus"))
                .andExpect(jsonPath("$.items[0].establishmentCategory").value("BAR"))
                .andExpect(jsonPath("$.items[0].neighborhood").value("Praia do Morro"))
                .andExpect(jsonPath("$.items[0].city").value("Guarapari"))
                .andExpect(jsonPath("$.items[0].timezone").value("America/Manaus"))
                .andExpect(jsonPath("$.items[0].startsAt").value(org.hamcrest.Matchers.endsWith("-04:00")))
                .andExpect(jsonPath("$.items[0].interestedCount").value(0))
                .andExpect(jsonPath("$.items[0].myRsvpStatus").doesNotExist());
    }
}
