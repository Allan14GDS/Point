package com.point.api.event.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Agenda da cidade com relógio real: contagens e {@code myRsvpStatus} corretos e número fixo de consultas (sem N+1). */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class CityAgendaRsvpIntegrationTest {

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
    private EntityManagerFactory emf;

    private String anaToken;
    private String betoToken;
    private UUID anaId;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("TRUNCATE event_rsvps, events_and_promos, checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        JsonNode ana = register("ana");
        anaToken = ana.get("accessToken").asText();
        anaId = UUID.fromString(ana.at("/user/id").asText());
        betoToken = register("beto").get("accessToken").asText();
    }

    private JsonNode register(String username) throws Exception {
        return json.readTree(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"username\":\"%s\",\"email\":\"%s@exemplo.com\",\"password\":\"senha-forte-123\"}"
                                .formatted(username, username, username)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private UUID place(String slug, String subscription) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, city, state, latitude, longitude, timezone, subscription_status)
                VALUES (?, ?, ?, ?, 'BAR', 2, 'Rua A, 1', 'Guarapari', 'ES', -20.67, -40.49, 'America/Sao_Paulo', ?)""",
                id, anaId, slug, slug, subscription);
        return id;
    }

    private UUID event(UUID place, String title, long startMinutes) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO events_and_promos (id, establishment_id, title, type, starts_at, ends_at)
                VALUES (?, ?, ?, 'EVENT', now() + ? * interval '1 minute', now() + (? + 120) * interval '1 minute')""",
                id, place, title, startMinutes, startMinutes);
        return id;
    }

    private void rsvp(UUID place, UUID event, String token, String status) throws Exception {
        mvc.perform(put("/api/establishments/{p}/events/{e}/rsvp", place, event)
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void contadoresEMeuRsvpVemDeUmaConsultaEmLoteEOsInativosNaoAparecem() throws Exception {
        UUID bar = place("bar-da-praia", "ACTIVE");
        UUID bistro = place("bistro-da-orla", "TRIAL");
        UUID vencido = place("quiosque-atlantico", "PAST_DUE");
        UUID musica = event(bar, "Música ao vivo", 10);
        UUID jantar = event(bistro, "Jantar acústico", 30);
        event(vencido, "Evento escondido", 20);
        rsvp(bar, musica, anaToken, "CONFIRMED");
        rsvp(bar, musica, betoToken, "INTERESTED");
        rsvp(bistro, jantar, betoToken, "CONFIRMED");

        // Visitante: contadores, sem myRsvpStatus.
        mvc.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].title").value("Música ao vivo"))
                .andExpect(jsonPath("$.items[0].confirmedCount").value(1))
                .andExpect(jsonPath("$.items[0].interestedCount").value(1))
                .andExpect(jsonPath("$.items[0].myRsvpStatus").doesNotExist())
                .andExpect(jsonPath("$.items[1].title").value("Jantar acústico"))
                .andExpect(jsonPath("$.items[1].confirmedCount").value(1));

        // Ana logada: o dela é CONFIRMED na música e nada no jantar.
        mvc.perform(get("/api/events").header("Authorization", "Bearer " + anaToken))
                .andExpect(jsonPath("$.items[0].myRsvpStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.items[1].myRsvpStatus").doesNotExist());
        mvc.perform(get("/api/events").header("Authorization", "Bearer " + betoToken))
                .andExpect(jsonPath("$.items[0].myRsvpStatus").value("INTERESTED"))
                .andExpect(jsonPath("$.items[1].myRsvpStatus").value("CONFIRMED"));
    }

    @Test
    void onumeroDeConsultasNaoCrescecomOTamanhoDaPagina() throws Exception {
        UUID a = place("bar-a", "ACTIVE");
        UUID b = place("bar-b", "ACTIVE");
        UUID first = event(a, "Primeiro", 5);
        event(b, "Segundo", 6);
        rsvp(a, first, anaToken, "CONFIRMED");

        long small = statements(anaToken);
        for (int i = 0; i < 10; i++) {
            UUID ev = event(i % 2 == 0 ? a : b, "Extra " + i, 10 + i);
            rsvp(i % 2 == 0 ? a : b, ev, betoToken, "INTERESTED");
        }
        long large = statements(anaToken);

        mvc.perform(get("/api/events")).andExpect(jsonPath("$.items.length()").value(12));
        // ids + eventos + locais + contagens de RSVP + meu RSVP = 5, com 2 ou com 12 eventos.
        assertThat(small).isEqualTo(large).isLessThanOrEqualTo(5);
        assertThat(statements(null)).isLessThanOrEqualTo(4);
    }

    /** Consultas SQL que o Hibernate preparou durante um GET /api/events. */
    private long statements(String token) throws Exception {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        var req = get("/api/events").param("size", "50");
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        mvc.perform(req).andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }
}
