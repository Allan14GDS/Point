package com.point.api.chat.web;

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

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fluxo completo contra PostgreSQL real: Flyway, validação do schema pelo Hibernate, leitura de horários
 * (LocalTime sem deslocamento de fuso), envio/bloqueio do chat e paginação por cursor.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class ChatFlowIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private String token;
    private UUID userId;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("TRUNCATE chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Ana","username":"ana","email":"ana@exemplo.com","password":"senha-forte-123"}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode auth = json.readTree(body);
        token = auth.get("accessToken").asText();
        userId = UUID.fromString(auth.get("user").get("id").asText());
    }

    private UUID establishment(String name, boolean openNow) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, city, state, latitude, longitude)
                VALUES (?, ?, ?, ?, 'BAR', 2, 'Rua A, 1', 'Recife', 'PE', -8.05, -34.9)""",
                id, userId, name, name.toLowerCase().replace(' ', '-'));
        if (openNow) {
            // 24h (06:00 -> 06:00) em todos os dias: aberto em qualquer instante em que o teste rodar.
            for (int dow = 0; dow < 7; dow++) {
                jdbc.update("""
                        INSERT INTO establishment_regular_hours (establishment_id, day_of_week, open_time, close_time, closes_next_day)
                        VALUES (?, ?, '06:00', '06:00', true)""", id, dow);
            }
        }
        return id;
    }

    private void send(UUID place, String content) throws Exception {
        mvc.perform(post("/api/establishments/{id}/chat/messages", place)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("content", content))))
                .andExpect(status().isCreated());
    }

    @Test
    void horariosDoBancoSaoLidosSemDeslocamentoDeFuso() throws Exception {
        UUID place = establishment("Bar Aberto", true);

        String body = mvc.perform(get("/api/establishments/{id}", place))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Bar Aberto"))
                .andExpect(jsonPath("$.status.open").value(true))
                .andReturn().getResponse().getContentAsString();

        ZonedDateTime opensAt = ZonedDateTime.parse(json.readTree(body).at("/status/opensAt").asText());
        assertThat(opensAt.withZoneSameInstant(SP).toLocalTime()).isEqualTo(LocalTime.of(6, 0));
    }

    @Test
    void chatFechadoRetorna403SemGravar() throws Exception {
        UUID place = establishment("Bar Fechado", false);

        mvc.perform(post("/api/establishments/{id}/chat/messages", place)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"tá aberto?\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CHAT_CLOSED"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM chat_messages", Integer.class)).isZero();
    }

    @Test
    void paginaPorCursorDoIdEMostraAutorNuloAposExclusaoDaConta() throws Exception {
        UUID place = establishment("Bar Aberto", true);
        for (int i = 1; i <= 5; i++) {
            send(place, "msg " + i);
        }

        String first = mvc.perform(get("/api/establishments/{id}/chat/messages", place).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].content").value("msg 5"))
                .andExpect(jsonPath("$.items[1].content").value("msg 4"))
                .andExpect(jsonPath("$.items[0].author.username").value("ana"))
                .andReturn().getResponse().getContentAsString();
        String cursor = json.readTree(first).get("nextCursor").asText();
        assertThat(cursor).isEqualTo(json.readTree(first).at("/items/1/id").asText());

        String second = mvc.perform(get("/api/establishments/{id}/chat/messages", place)
                        .param("size", "2").param("cursor", cursor))
                .andExpect(jsonPath("$.items[0].content").value("msg 3"))
                .andExpect(jsonPath("$.items[1].content").value("msg 2"))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get("/api/establishments/{id}/chat/messages", place)
                        .param("size", "2").param("cursor", json.readTree(second).get("nextCursor").asText()))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].content").value("msg 1"))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());

        // LGPD: conta removida -> mensagens continuam, autor vira nulo.
        jdbc.update("UPDATE establishments SET owner_id = ? WHERE id = ?", registerOther(), place);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
        mvc.perform(get("/api/establishments/{id}/chat/messages", place).param("size", "1"))
                .andExpect(jsonPath("$.items[0].content").value("msg 5"))
                .andExpect(jsonPath("$.items[0].author").doesNotExist());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM chat_messages", Integer.class)).isEqualTo(5);
    }

    @Test
    void listagemMostraSoAssinaturasVisiveis() throws Exception {
        establishment("Bar Aberto", true);
        UUID canceled = establishment("Bar Cancelado", false);
        jdbc.update("UPDATE establishments SET subscription_status = 'CANCELED' WHERE id = ?", canceled);

        mvc.perform(get("/api/establishments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Bar Aberto"))
                .andExpect(jsonPath("$.items[0].status.open").value(true))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void assinaturaInativaBloqueiaDetalheEEnvioDoChat() throws Exception {
        for (String inactive : new String[] {"PAST_DUE", "CANCELED"}) {
            UUID place = establishment("Bar " + inactive.toLowerCase().replace('_', '-'), true);
            jdbc.update("UPDATE establishments SET subscription_status = ? WHERE id = ?", inactive, place);

            mvc.perform(get("/api/establishments/{id}", place))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));
            mvc.perform(post("/api/establishments/{id}/chat/messages", place)
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"oi\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM chat_messages", Integer.class)).isZero();
    }

    @Test
    void listagemExpoeFusoEUsaConsultasEmLote() throws Exception {
        for (int i = 1; i <= 3; i++) {
            establishment("Bar " + i, true);
        }
        jdbc.update("UPDATE establishments SET timezone = 'America/Recife'");

        mvc.perform(get("/api/establishments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].timezone").value("America/Recife"))
                .andExpect(jsonPath("$.items[2].status.open").value(true));
    }

    @Test
    void cadastroRepetidoRetorna409() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Outra","username":"outra","email":"ANA@exemplo.com","password":"senha-forte-123"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Outra","username":"ANA","email":"outra@exemplo.com","password":"senha-forte-123"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    private UUID registerOther() {
        UUID other = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, name, username, email, role) VALUES (?, 'Dono', 'dono', 'dono@exemplo.com', 'ESTABLISHMENT_OWNER')", other);
        return other;
    }
}
