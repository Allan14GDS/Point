package com.point.api.common.concurrency;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Requisições simultâneas reais contra PostgreSQL. Cada cenário repete várias vezes para expor a corrida. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class ConcurrencyIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    private static final int THREADS = 8;
    private static final int ROUNDS = 5;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private String token;
    private UUID bar;

    record Reply(int status, String code) {
    }

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("TRUNCATE event_rsvps, events_and_promos, checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        String body = mvc.perform(register("dono", "dono@exemplo.com")).andReturn().getResponse().getContentAsString();
        token = json.readTree(body).get("accessToken").asText();
        // A role do token (USER) não serve ao painel: ajusta no banco e emite outro pelo login.
        jdbc.update("UPDATE users SET role = 'ESTABLISHMENT_OWNER'");
        token = json.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dono@exemplo.com\",\"password\":\"senha-forte-123\"}"))
                .andReturn().getResponse().getContentAsString()).get("accessToken").asText();
        bar = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, city, state, latitude, longitude, subscription_status)
                VALUES (?, (SELECT id FROM users), 'Bar', 'bar', 'BAR', 2, 'Rua A, 1', 'Recife', 'PE', -8.05, -34.9, 'ACTIVE')""", bar);
    }

    private static MockHttpServletRequestBuilder register(String username, String email) {
        return post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(
                "{\"name\":\"N\",\"username\":\"%s\",\"email\":\"%s\",\"password\":\"senha-forte-123\"}"
                        .formatted(username, email));
    }

    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, String body) {
        return request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    /** Dispara {@value #THREADS} requisições liberadas pelo mesmo latch. */
    private List<Reply> fire(IntFunction<MockHttpServletRequestBuilder> request) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Reply>> futures = IntStream.range(0, THREADS).mapToObj(i -> pool.submit(() -> {
                MockHttpServletRequestBuilder prepared = request.apply(i);
                ready.countDown();
                start.await();
                var response = mvc.perform(prepared).andReturn().getResponse();
                String content = response.getContentAsString();
                String code = content.isEmpty() ? "" : json.readTree(content).path("code").asText();
                return new Reply(response.getStatus(), code);
            })).toList();
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Reply> replies = new ArrayList<>();
            for (Future<Reply> future : futures) {
                replies.add(future.get(30, TimeUnit.SECONDS));
            }
            return replies;
        } finally {
            pool.shutdownNow();
        }
    }

    private static void assertOneWinner(List<Reply> replies, String loserCode) {
        assertThat(replies).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(replies).filteredOn(r -> r.status() != 201).containsOnly(new Reply(409, loserCode));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    @RepeatedTest(ROUNDS)
    void checkinSimultaneoTemUmSoSucesso() throws Exception {
        for (int dow = 0; dow < 7; dow++) {
            jdbc.update("INSERT INTO establishment_regular_hours (establishment_id, day_of_week, open_time, close_time, closes_next_day) VALUES (?, ?, '06:00', '06:00', true)", bar, dow);
        }

        assertOneWinner(fire(i -> authorized(post("/api/establishments/{id}/checkins", bar), "{}")), "ALREADY_CHECKED_IN");
        assertThat(count("checkins")).isEqualTo(1);
    }

    @RepeatedTest(ROUNDS)
    void cadastroSimultaneoComMesmoEmail() throws Exception {
        assertOneWinner(fire(i -> register("pessoa" + i, "mesma@exemplo.com")), "EMAIL_ALREADY_REGISTERED");
        assertThat(count("users")).isEqualTo(2);
    }

    @RepeatedTest(ROUNDS)
    void cadastroSimultaneoComMesmoUsername() throws Exception {
        assertOneWinner(fire(i -> register("mesmo", "p" + i + "@exemplo.com")), "USERNAME_TAKEN");
        assertThat(count("users")).isEqualTo(2);
    }

    @RepeatedTest(ROUNDS)
    void upsertSimultaneoDeExcecaoCriaUmaEAtualizaAsDemais() throws Exception {
        LocalDate date = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(3);

        List<Reply> replies = fire(i -> authorized(post("/api/owner/establishments/{id}/overrides", bar),
                "{\"date\":\"%s\",\"closed\":true,\"reason\":\"r%d\"}".formatted(date, i)));

        assertThat(replies).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(replies).filteredOn(r -> r.status() == 200).hasSize(THREADS - 1);
        assertThat(count("establishment_hour_overrides")).isEqualTo(1);
    }

    @RepeatedTest(ROUNDS)
    void putHoursSimultaneoDeixaAGradeDeUmaUnicaRequisicao() throws Exception {
        // Metade grava o dia i, metade o mesmo dia 0: cobre mistura de grades e colisão na unique.
        List<Reply> replies = fire(i -> authorized(put("/api/owner/establishments/{id}/hours", bar),
                "{\"days\":[{\"dayOfWeek\":%d,\"openTime\":\"18:00\",\"closeTime\":\"23:00\"}]}".formatted(i < 4 ? i % 7 : 0)));

        assertThat(replies).extracting(Reply::status).containsOnly(200);
        assertThat(count("establishment_regular_hours")).isEqualTo(1);
    }
}
