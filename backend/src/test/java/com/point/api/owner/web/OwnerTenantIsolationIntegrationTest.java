package com.point.api.owner.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Isolamento entre donos contra PostgreSQL real: IDOR cruzado e ADMIN sem posse. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class OwnerTenantIsolationIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private String tokenA;
    private String tokenB;
    private String adminToken;
    private UUID barA;
    private UUID barB;
    private UUID eventB;
    private final LocalDate date = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(3);

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("TRUNCATE event_rsvps, events_and_promos, checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        UUID a = userId("donoa", "ESTABLISHMENT_OWNER");
        UUID b = userId("donob", "ESTABLISHMENT_OWNER");
        userId("admin", "ADMIN");
        tokenA = login("donoa");
        tokenB = login("donob");
        adminToken = login("admin");
        barA = place("bar-a", a, "ACTIVE");
        barB = place("bar-b", b, "ACTIVE");
        eventB = UUID.randomUUID();
        jdbc.update("INSERT INTO events_and_promos (id, establishment_id, title, type, starts_at) VALUES (?, ?, 'Festa B', 'EVENT', now() + interval '2 days')", eventB, barB);
        jdbc.update("INSERT INTO establishment_hour_overrides (establishment_id, override_date, is_closed) VALUES (?, ?, true)", barB, date);
    }

    /** Cadastra pela API (hash real) e ajusta a role no banco; o token deve ser emitido depois, no login. */
    private UUID userId(String username, String role) throws Exception {
        JsonNode auth = json.readTree(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"username\":\"%s\",\"email\":\"%s@exemplo.com\",\"password\":\"senha-forte-123\"}"
                                .formatted(username, username, username)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        UUID id = UUID.fromString(auth.at("/user/id").asText());
        jdbc.update("UPDATE users SET role = ? WHERE id = ?", role, id);
        return id;
    }

    private String login(String username) throws Exception {
        return json.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s@exemplo.com\",\"password\":\"senha-forte-123\"}".formatted(username)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }

    private UUID place(String slug, UUID owner, String subscription) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, city, state, latitude, longitude, subscription_status)
                VALUES (?, ?, ?, ?, 'BAR', 2, 'Rua A, 1', 'Recife', 'PE', -8.05, -34.9, ?)""", id, owner, slug, slug, subscription);
        return id;
    }

    private ResultActions call(MockHttpServletRequestBuilder req, String token, String body) throws Exception {
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(req);
    }

    private String url(UUID place, String suffix) {
        return "/api/owner/establishments/" + place + suffix;
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private void assertBarBIntact() {
        assertThat(jdbc.queryForObject("SELECT name FROM establishments WHERE id = ?", String.class, barB)).isEqualTo("bar-b");
        assertThat(count("SELECT count(*) FROM events_and_promos WHERE establishment_id = ? AND title = 'Festa B'", barB)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM events_and_promos")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM establishment_hour_overrides WHERE establishment_id = ?", barB)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM establishment_regular_hours")).isZero();
    }

    @Test
    void donoNaoApagaEventoAlheioPassandoOProprioEstabelecimento() throws Exception {
        call(delete(url(barA, "/events/" + eventB)), tokenA, null)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("EVENT_NOT_FOUND"));
        call(delete(url(barB, "/events/" + eventB)), tokenA, null)
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        assertBarBIntact();
    }

    @Test
    void rsvpNaoAlcancaEventoDeOutroLocalPelaUrl() throws Exception {
        call(put("/api/establishments/{p}/events/{e}/rsvp", barA, eventB), tokenA, "{\"status\":\"CONFIRMED\"}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("EVENT_NOT_FOUND"));
        assertThat(count("SELECT count(*) FROM event_rsvps")).isZero();
    }

    @Test
    void listagemEExclusaoDeExcecaoFicamNoProprioLocal() throws Exception {
        call(get(url(barA, "/events")), tokenA, null).andExpect(jsonPath("$.items").isEmpty());
        call(get(url(barA, "/overrides")), tokenA, null).andExpect(jsonPath("$.items").isEmpty());
        call(delete(url(barA, "/overrides/" + date)), tokenA, null).andExpect(status().isNoContent());
        call(get("/api/owner/establishments"), tokenA, null)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(barA.toString()));
        assertBarBIntact();
    }

    @Test
    void adminSemPosseRecebe403EmTudo() throws Exception {
        String override = "{\"date\":\"" + date.plusDays(1) + "\",\"closed\":true}";
        String event = "{\"title\":\"X\",\"type\":\"EVENT\",\"startsAt\":\"" + LocalDateTime.now().plusDays(2).withNano(0) + "\"}";

        for (ResultActions result : new ResultActions[] {
                call(get(url(barB, "")), adminToken, null),
                call(patch(url(barB, "")), adminToken, "{\"name\":\"Admin\"}"),
                call(put(url(barB, "/hours")), adminToken, "{\"days\":[]}"),
                call(get(url(barB, "/overrides")), adminToken, null),
                call(post(url(barB, "/overrides")), adminToken, override),
                call(delete(url(barB, "/overrides/" + date)), adminToken, null),
                call(get(url(barB, "/events")), adminToken, null),
                call(post(url(barB, "/events")), adminToken, event),
                call(delete(url(barB, "/events/" + eventB)), adminToken, null)}) {
            result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        call(get("/api/owner/establishments"), adminToken, null).andExpect(jsonPath("$.items").isEmpty());
        assertBarBIntact();
    }

    @Test
    void donoLegitimoContinuaGerindoOProprioEvento() throws Exception {
        call(delete(url(barB, "/events/" + eventB)), tokenB, null).andExpect(status().isNoContent());
        assertThat(count("SELECT count(*) FROM events_and_promos")).isZero();
    }
}
