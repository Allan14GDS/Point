package com.point.api.event.web;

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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Agenda e RSVP contra PostgreSQL real: vigência, contadores em lote, upsert/concorrência e destaque na descoberta. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class EventFlowIntegrationTest {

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
    private UUID bar;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("TRUNCATE event_rsvps, events_and_promos, checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        JsonNode ana = register("ana");
        anaToken = ana.get("accessToken").asText();
        anaId = UUID.fromString(ana.at("/user/id").asText());
        betoToken = register("beto").get("accessToken").asText();
        bar = place("bar-do-ze");
    }

    private JsonNode register(String username) throws Exception {
        return json.readTree(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"username\":\"%s\",\"email\":\"%s@exemplo.com\",\"password\":\"senha-forte-123\"}"
                                .formatted(username, username, username)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private UUID place(String slug) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, city, state, latitude, longitude, timezone)
                VALUES (?, ?, ?, ?, 'BAR', 2, 'Rua A, 1', 'Recife', 'PE', -8.05, -34.9, 'America/Recife')""", id, anaId, slug, slug);
        return id;
    }

    /** startMinutes/endMinutes relativos a agora (negativo = passado); end nulo = sem término. */
    private UUID event(UUID place, String title, String type, long startMinutes, Long endMinutes) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO events_and_promos (id, establishment_id, title, type, starts_at, ends_at)
                VALUES (?, ?, ?, ?, now() + ? * interval '1 minute', CASE WHEN ?::bigint IS NULL THEN NULL ELSE now() + ?::bigint * interval '1 minute' END)""",
                id, place, title, type, startMinutes, endMinutes, endMinutes);
        return id;
    }

    private ResultActions send(MockHttpServletRequestBuilder req, String token, String body) throws Exception {
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(req);
    }

    private ResultActions rsvp(UUID place, UUID event, String token, String status) throws Exception {
        return send(put("/api/establishments/{p}/events/{e}/rsvp", place, event), token, "{\"status\":\"" + status + "\"}");
    }

    private int rows() {
        return jdbc.queryForObject("SELECT count(*) FROM event_rsvps", Integer.class);
    }

    @Test
    void listaSoVigentesEmOrdemCronologicaComContadoresEMeuRsvp() throws Exception {
        event(bar, "Já acabou", "EVENT", -300, -60L);                  // encerrado: fora
        event(bar, "Sem fim e antigo", "PROMO", -600, null);           // sem término, passou das 6h: fora
        UUID depois = event(bar, "Daqui a 3 dias", "EVENT", 4320, 4560L);
        UUID agora = event(bar, "Em andamento", "LINEUP", -30, 120L);
        UUID semFim = event(bar, "Sem fim recente", "PROMO", -60, null);   // dentro das 6h presumidas: entra
        UUID outro = place("outro-bar");
        event(outro, "De outro local", "EVENT", 60, 120L);

        rsvp(bar, agora, anaToken, "CONFIRMED").andExpect(status().isOk());
        rsvp(bar, agora, betoToken, "INTERESTED").andExpect(status().isOk());
        rsvp(bar, depois, betoToken, "INTERESTED").andExpect(status().isOk());

        // Visitante: contadores sim, myRsvpStatus não.
        mvc.perform(get("/api/establishments/{id}/events", bar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].title").value("Sem fim recente"))
                .andExpect(jsonPath("$.items[1].title").value("Em andamento"))
                .andExpect(jsonPath("$.items[2].title").value("Daqui a 3 dias"))
                .andExpect(jsonPath("$.items[1].confirmedCount").value(1))
                .andExpect(jsonPath("$.items[1].interestedCount").value(1))
                .andExpect(jsonPath("$.items[2].interestedCount").value(1))
                .andExpect(jsonPath("$.items[0].confirmedCount").value(0))
                .andExpect(jsonPath("$.items[1].myRsvpStatus").doesNotExist())
                .andExpect(jsonPath("$.hasNext").value(false));
        // Logada: o próprio status; horário com o offset do fuso do local.
        String body = send(get("/api/establishments/{id}/events", bar), anaToken, null)
                .andExpect(jsonPath("$.items[1].myRsvpStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.items[2].myRsvpStatus").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(body).at("/items/1/startsAt").asText()).endsWith("-03:00");
        assertThat(semFim).isNotNull();

        // Paginação.
        mvc.perform(get("/api/establishments/{id}/events", bar).param("size", "2"))
                .andExpect(jsonPath("$.items.length()").value(2)).andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get("/api/establishments/{id}/events", bar).param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void criaTrocaRepeteERemoveRsvp() throws Exception {
        UUID ev = event(bar, "Banda", "LINEUP", 60, 240L);

        rsvp(bar, ev, anaToken, "INTERESTED").andExpect(status().isOk())
                .andExpect(jsonPath("$.myRsvpStatus").value("INTERESTED"))
                .andExpect(jsonPath("$.interestedCount").value(1))
                .andExpect(jsonPath("$.confirmedCount").value(0));
        // Troca: sai de "interesse" e entra em "eu vou" (continua 1 linha).
        rsvp(bar, ev, anaToken, "CONFIRMED").andExpect(status().isOk())
                .andExpect(jsonPath("$.myRsvpStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.interestedCount").value(0))
                .andExpect(jsonPath("$.confirmedCount").value(1));
        // Repetir é idempotente.
        rsvp(bar, ev, anaToken, "CONFIRMED").andExpect(status().isOk()).andExpect(jsonPath("$.confirmedCount").value(1));
        assertThat(rows()).isEqualTo(1);

        send(delete("/api/establishments/{p}/events/{e}/rsvp", bar, ev), anaToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRsvpStatus").doesNotExist())
                .andExpect(jsonPath("$.confirmedCount").value(0));
        assertThat(rows()).isZero();
        // Remover de novo não falha.
        send(delete("/api/establishments/{p}/events/{e}/rsvp", bar, ev), anaToken, null).andExpect(status().isOk());
    }

    @Test
    void rsvpsSimultaneosDoMesmoUsuarioNaoGeram500() throws Exception {
        UUID ev = event(bar, "Banda", "LINEUP", 60, 240L);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Integer>> calls = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                String status = i % 2 == 0 ? "INTERESTED" : "CONFIRMED";
                calls.add(() -> rsvp(bar, ev, anaToken, status).andReturn().getResponse().getStatus());
            }
            for (Future<Integer> f : pool.invokeAll(calls)) {
                assertThat(f.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(rows()).isEqualTo(1);
    }

    @Test
    void eventoDeOutroLocalEncerradoEStatusInvalidoSaoRecusados() throws Exception {
        UUID other = place("outro-bar");
        UUID doOutro = event(other, "De outro local", "EVENT", 60, 120L);
        UUID encerrado = event(bar, "Encerrado", "EVENT", -300, -60L);
        UUID ok = event(bar, "Banda", "LINEUP", 60, 240L);

        rsvp(bar, doOutro, anaToken, "CONFIRMED").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EVENT_NOT_FOUND"));
        send(delete("/api/establishments/{p}/events/{e}/rsvp", bar, doOutro), anaToken, null).andExpect(status().isNotFound());
        rsvp(bar, encerrado, anaToken, "CONFIRMED").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EVENT_ENDED"));
        rsvp(bar, UUID.randomUUID(), anaToken, "CONFIRMED").andExpect(status().isNotFound());
        rsvp(bar, ok, anaToken, "TALVEZ").andExpect(status().isBadRequest());
        send(put("/api/establishments/{p}/events/{e}/rsvp", bar, ok), anaToken, "{}").andExpect(status().isBadRequest());
        rsvp(bar, ok, null, "CONFIRMED").andExpect(status().isUnauthorized());
        send(delete("/api/establishments/{p}/events/{e}/rsvp", bar, ok), null, null).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/establishments/{id}/events", UUID.randomUUID())).andExpect(status().isNotFound());
        assertThat(rows()).isZero();
    }

    @Test
    void assinaturaInativaRetorna403EmTodasAsOperacoes() throws Exception {
        UUID ev = event(bar, "Banda", "LINEUP", 60, 240L);
        for (String inactive : new String[] {"PAST_DUE", "CANCELED"}) {
            jdbc.update("UPDATE establishments SET subscription_status = ? WHERE id = ?", inactive, bar);

            mvc.perform(get("/api/establishments/{id}/events", bar))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));
            rsvp(bar, ev, anaToken, "CONFIRMED")
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));
            send(delete("/api/establishments/{p}/events/{e}/rsvp", bar, ev), anaToken, null)
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));
        }
        assertThat(rows()).isZero();
    }

    @Test
    void descobertaTrazODestaqueDoPrimeiroEventoVigenteDosProximosDias() throws Exception {
        event(bar, "Já acabou", "EVENT", -300, -60L);
        event(bar, "Mais tarde", "EVENT", 600, 800L);
        UUID agora = event(bar, "Rolando agora", "PROMO", -30, 90L);
        UUID semDestaque = place("so-longe");
        event(semDestaque, "Daqui a 20 dias", "EVENT", 20 * 1440, 20 * 1440 + 120L); // fora do horizonte de 7 dias
        place("sem-evento");

        String body = mvc.perform(get("/api/establishments"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        for (JsonNode item : json.readTree(body).get("items")) {
            switch (item.get("slug").asText()) {
                case "bar-do-ze" -> {
                    assertThat(item.at("/featuredEvent/title").asText()).isEqualTo("Rolando agora");
                    assertThat(item.at("/featuredEvent/type").asText()).isEqualTo("PROMO");
                    assertThat(item.at("/featuredEvent/id").asText()).isEqualTo(agora.toString());
                    assertThat(item.at("/featuredEvent/startsAt").asText()).endsWith("-03:00");
                }
                default -> assertThat(item.get("featuredEvent").isNull()).isTrue();
            }
        }
    }
}
