package com.point.api.checkin.web;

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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Check-in contra PostgreSQL real: constraint de unicidade, noite operacional e contagem na descoberta. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class CheckinFlowIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private String anaToken;
    private String betoToken;
    private UUID anaId;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("TRUNCATE checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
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

    private UUID place(String slug, boolean open) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, city, state, latitude, longitude)
                VALUES (?, ?, ?, ?, 'BAR', 2, 'Rua A, 1', 'Recife', 'PE', -8.05, -34.9)""", id, anaId, slug, slug);
        if (open) { // 24h (06:00 -> 06:00) todos os dias: aberto em qualquer instante
            for (int dow = 0; dow < 7; dow++) {
                jdbc.update("""
                        INSERT INTO establishment_regular_hours (establishment_id, day_of_week, open_time, close_time, closes_next_day)
                        VALUES (?, ?, '06:00', '06:00', true)""", id, dow);
            }
        }
        return id;
    }

    private org.springframework.test.web.servlet.ResultActions checkIn(UUID place, String token, String body) throws Exception {
        var req = post("/api/establishments/{id}/checkins", place).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(req);
    }

    private LocalDate currentNight(UUID place) throws Exception {
        String body = mvc.perform(get("/api/establishments/{id}", place)).andReturn().getResponse().getContentAsString();
        return LocalDate.parse(json.readTree(body).at("/status/operationalDate").asText());
    }

    @Test
    void criaCheckinEContagemApareceNaDescobertaEmTodosOsCaminhos() throws Exception {
        UUID bar = place("bar-aberto", true);

        checkIn(bar, anaToken, "{\"anonymous\":false}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.anonymous").value(false));
        checkIn(bar, betoToken, "{\"anonymous\":true}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.anonymous").value(true));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM checkins WHERE operational_date = ?", Integer.class,
                currentNight(bar))).isEqualTo(2);

        // Visitante: vê a contagem (anônimos incluídos), mas não "checkedIn".
        mvc.perform(get("/api/establishments"))
                .andExpect(jsonPath("$.items[0].checkinCount").value(2))
                .andExpect(jsonPath("$.items[0].checkedIn").value(false));
        // Logado: estado próprio, inclusive o anonimato; o detalhe e o resumo concordam com a lista.
        mvc.perform(get("/api/establishments").header("Authorization", "Bearer " + betoToken))
                .andExpect(jsonPath("$.items[0].checkedIn").value(true))
                .andExpect(jsonPath("$.items[0].checkedInAnonymously").value(true));
        mvc.perform(get("/api/establishments/{id}", bar).header("Authorization", "Bearer " + anaToken))
                .andExpect(jsonPath("$.checkinCount").value(2))
                .andExpect(jsonPath("$.checkedIn").value(true))
                .andExpect(jsonPath("$.checkedInAnonymously").value(false));
        mvc.perform(get("/api/establishments/{id}/checkins/summary", bar).header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.checkedIn").value(true));
        mvc.perform(get("/api/establishments/{id}/checkins/summary", bar))
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.checkedIn").value(false));
    }

    @Test
    void segundoCheckinNaMesmaNoiteRetorna409SemDuplicar() throws Exception {
        UUID bar = place("bar-aberto", true);
        checkIn(bar, anaToken, "{}").andExpect(status().isCreated()); // corpo vazio = público

        checkIn(bar, anaToken, "{\"anonymous\":true}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_CHECKED_IN"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM checkins", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT is_anonymous FROM checkins", Boolean.class)).isFalse();
    }

    @Test
    void noiteAnteriorNaoImpedeNovoCheckinENaoContaNaNoiteAtual() throws Exception {
        UUID bar = place("bar-aberto", true);
        jdbc.update("INSERT INTO checkins (user_id, establishment_id, operational_date) VALUES (?, ?, ?)",
                anaId, bar, currentNight(bar).minusDays(1));

        mvc.perform(get("/api/establishments/{id}", bar).header("Authorization", "Bearer " + anaToken))
                .andExpect(jsonPath("$.checkinCount").value(0))
                .andExpect(jsonPath("$.checkedIn").value(false));
        checkIn(bar, anaToken, "{}").andExpect(status().isCreated()).andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void exigeLoginLocalAbertoEAssinaturaAtiva() throws Exception {
        checkIn(place("bar-aberto", true), null, "{}").andExpect(status().isUnauthorized());

        checkIn(place("bar-fechado", false), anaToken, "{}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ESTABLISHMENT_CLOSED"));

        UUID overdue = place("bar-vencido", true);
        jdbc.update("UPDATE establishments SET subscription_status = 'PAST_DUE' WHERE id = ?", overdue);
        checkIn(overdue, anaToken, "{}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));

        checkIn(UUID.randomUUID(), anaToken, "{}").andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM checkins", Integer.class)).isZero();
    }

    @Test
    void feedPublicoMostraVibeEEscondeIdentidadeDeAnonimos() throws Exception {
        UUID bar = place("bar-aberto", true);
        checkIn(bar, anaToken, "{\"vibeTags\":[\"animado\",\"dj\"],\"caption\":\"  Pista cheia!  \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vibeTags[0]").value("animado"))
                .andExpect(jsonPath("$.caption").value("Pista cheia!"));
        checkIn(bar, betoToken, "{\"anonymous\":true,\"vibeTags\":[\"animado\"],\"caption\":\"segredo do beto\"}")
                .andExpect(status().isCreated());

        String body = mvc.perform(get("/api/establishments/{id}/checkins", bar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.anonymousCount").value(1))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].username").value("ana"))
                .andExpect(jsonPath("$.items[0].caption").value("Pista cheia!"))
                .andExpect(jsonPath("$.items[0].vibeTags.length()").value(2))
                .andExpect(jsonPath("$.topVibes[0].tag").value("animado"))
                .andExpect(jsonPath("$.topVibes[0].count").value(2))
                .andExpect(jsonPath("$.topVibes[1].tag").value("dj"))
                .andReturn().getResponse().getContentAsString();
        // Nada do anônimo vaza, nem nome nem legenda.
        assertThat(body).doesNotContain("beto").doesNotContain("segredo");
        // createdAt sai com o offset do fuso do local (America/Sao_Paulo = -03:00 por padrão).
        assertThat(json.readTree(body).at("/items/0/createdAt").asText()).endsWith("-03:00");
    }

    @Test
    void feedPaginaEOrdenaDoMaisRecenteParaOMaisAntigo() throws Exception {
        UUID bar = place("bar-aberto", true);
        for (int i = 1; i <= 3; i++) {
            UUID user = UUID.randomUUID();
            jdbc.update("INSERT INTO users (id, name, username, email) VALUES (?, ?, ?, ?)", user, "U" + i, "user" + i, "user" + i + "@x.com");
            jdbc.update("INSERT INTO checkins (user_id, establishment_id, operational_date, created_at) VALUES (?, ?, ?, now() - ? * interval '1 minute')",
                    user, bar, currentNight(bar), 10 - i);
        }

        mvc.perform(get("/api/establishments/{id}/checkins", bar).param("size", "2"))
                .andExpect(jsonPath("$.items[0].username").value("user3"))
                .andExpect(jsonPath("$.items[1].username").value("user2"))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get("/api/establishments/{id}/checkins", bar).param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].username").value("user1"))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void validaVibeELegendaNoEndpoint() throws Exception {
        UUID bar = place("bar-aberto", true);

        checkIn(bar, anaToken, "{\"vibeTags\":[\"bombando\"]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_VIBE_TAG"));
        checkIn(bar, anaToken, "{\"vibeTags\":[\"animado\",\"lotado\",\"dj\",\"fila\"]}")
                .andExpect(status().isBadRequest());
        checkIn(bar, anaToken, "{\"caption\":\"" + "x".repeat(281) + "\"}").andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM checkins", Integer.class)).isZero();
    }
}
