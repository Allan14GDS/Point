package com.point.api.common.error;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Contrato de erro em servidor real (porta aleatória): o MockMvc não reproduz o dispatch para /error. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class ApiErrorContractIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final String PASSWORD_72 = "a".repeat(72);
    private static final String MAX_PAGE = String.valueOf(Integer.MAX_VALUE);

    @TestConfiguration
    static class FailingEndpoint {
        @RestController
        static class Boom {
            @GetMapping("/api/establishments/__boom")
            String boom() {
                throw new IllegalStateException("segredo-interno");
            }
        }
    }

    @LocalServerPort
    private int port;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private final HttpClient http = HttpClient.newHttpClient();
    private String ownerToken;
    private UUID bar;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("TRUNCATE event_rsvps, events_and_promos, checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        send("POST", "/api/auth/register", null,
                "{\"name\":\"Dono\",\"username\":\"dono\",\"email\":\"dono@exemplo.com\",\"password\":\"%s\"}".formatted(PASSWORD_72));
        jdbc.update("UPDATE users SET role = 'ESTABLISHMENT_OWNER'");
        ownerToken = body(login(PASSWORD_72)).get("accessToken").asText();
        bar = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, city, state, latitude, longitude, subscription_status)
                VALUES (?, (SELECT id FROM users), 'Bar', 'bar', 'BAR', 2, 'Rua A, 1', 'Recife', 'PE', -8.05, -34.9, 'ACTIVE')""", bar);
        for (int dow = 0; dow < 7; dow++) {
            jdbc.update("INSERT INTO establishment_regular_hours (establishment_id, day_of_week, open_time, close_time, closes_next_day) VALUES (?, ?, '06:00', '06:00', true)", bar, dow);
        }
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> login(String password) throws Exception {
        return send("POST", "/api/auth/login", null,
                "{\"email\":\"dono@exemplo.com\",\"password\":\"%s\"}".formatted(password));
    }

    private JsonNode body(HttpResponse<String> response) throws Exception {
        return json.readTree(response.body());
    }

    private void assertProblem(HttpResponse<String> response, int status) throws Exception {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        assertThat(body(response).get("status").asInt()).isEqualTo(status);
        assertThat(response.body()).doesNotContain("Exception", "com.point");
    }

    private void assertCode(HttpResponse<String> response, int status, String code) throws Exception {
        assertProblem(response, status);
        assertThat(body(response).path("code").asText()).isEqualTo(code);
    }

    // --- ProblemDetail ---------------------------------------------------------------------------------------

    @Test
    void jsonMalformadoUuidDataECampoInvalidosViramProblemDetail() throws Exception {
        assertProblem(send("POST", "/api/auth/login", null, "{\"email\":"), 400);
        assertProblem(send("GET", "/api/establishments/nao-e-uuid", null, null), 400);
        assertProblem(send("GET", "/api/establishments/" + bar + "/chat/messages?date=2026-13-45", null, null), 400);
        assertProblem(send("POST", "/api/auth/register", null, "{\"name\":\"\"}"), 400);
    }

    // --- check-in --------------------------------------------------------------------------------------------

    @Test
    void maisDeTresTagsElegendaLongaTrazemOsCodigosDocumentados() throws Exception {
        String url = "/api/establishments/" + bar + "/checkins";

        assertCode(send("POST", url, ownerToken, "{\"vibeTags\":[\"animado\",\"lotado\",\"dj\",\"fila\"]}"),
                400, "TOO_MANY_VIBE_TAGS");
        assertCode(send("POST", url, ownerToken, "{\"caption\":\"" + "x".repeat(281) + "\"}"), 400, "CAPTION_TOO_LONG");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM checkins", Integer.class)).isZero();
    }

    // --- horizonte de eventos --------------------------------------------------------------------------------

    @Test
    void terminoDeEventoRespeitaOHorizonteDeUmAno() throws Exception {
        String url = "/api/owner/establishments/" + bar + "/events";
        LocalDateTime start = LocalDateTime.now(SP).plusDays(1).withNano(0);
        String event = "{\"title\":\"X\",\"type\":\"PROMO\",\"startsAt\":\"%s\",\"endsAt\":\"%s\"}";

        assertCode(send("POST", url, ownerToken, event.formatted(start, "2099-01-01T00:00:00")), 400, "INVALID_PERIOD");
        assertCode(send("POST", url, ownerToken, event.formatted(start, start.plusDays(400))), 400, "INVALID_PERIOD");
        assertThat(send("POST", url, ownerToken, event.formatted(start, start.plusDays(300))).statusCode()).isEqualTo(201);
    }

    // --- paginação -------------------------------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"/api/establishments", "/api/events", "/api/establishments/{id}/checkins",
            "/api/establishments/{id}/events", "/api/establishments/{id}/chat/messages", "/api/owner/establishments",
            "/api/owner/establishments/{id}/overrides", "/api/owner/establishments/{id}/events"})
    void paginaAbsurdaNaoQuebra(String path) throws Exception {
        HttpResponse<String> response = send("GET",
                path.replace("{id}", bar.toString()) + "?page=" + MAX_PAGE + "&size=100", ownerToken, null);

        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    // --- /error ----------------------------------------------------------------------------------------------

    @Test
    void erroNaoTratadoEh500ParaAnonimoSemVazarDetalhes() throws Exception {
        for (String token : new String[] {null, ownerToken}) {
            HttpResponse<String> response = send("GET", "/api/establishments/__boom", token, null);

            assertThat(response.statusCode()).isEqualTo(500);
            assertThat(response.body()).doesNotContain("segredo-interno", "IllegalStateException", "trace");
        }
    }

    @Test
    void chamadaDiretaAoErrorContinuaProtegida() throws Exception {
        assertThat(send("GET", "/error", null, null).statusCode()).isEqualTo(401);
    }

    // --- login -----------------------------------------------------------------------------------------------

    @Test
    void senhaAcimaDe72BytesNoLoginEhCredencialInvalida() throws Exception {
        assertThat(login(PASSWORD_72).statusCode()).isEqualTo(200);
        // BCrypt ignora o que passa de 72 bytes: sem checagem, o sufixo extra autenticaria.
        assertCode(login(PASSWORD_72 + "sufixo"), 401, "INVALID_CREDENTIALS");
        assertCode(login("ç".repeat(100)), 401, "INVALID_CREDENTIALS");
        assertCode(send("POST", "/api/auth/login", null,
                "{\"email\":\"ninguem@exemplo.com\",\"password\":\"%s\"}".formatted("ç".repeat(100))),
                401, "INVALID_CREDENTIALS");
    }
}
