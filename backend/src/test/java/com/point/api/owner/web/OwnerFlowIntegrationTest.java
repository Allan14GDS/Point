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

/** Painel B2B contra PostgreSQL real: RBAC, posse, assinatura, horários/exceções refletindo no chat, eventos. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class OwnerFlowIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final String ALL_DAYS_24H = """
            {"days":[{"dayOfWeek":0,"openTime":"06:00","closeTime":"06:00"},{"dayOfWeek":1,"openTime":"06:00","closeTime":"06:00"},
            {"dayOfWeek":2,"openTime":"06:00","closeTime":"06:00"},{"dayOfWeek":3,"openTime":"06:00","closeTime":"06:00"},
            {"dayOfWeek":4,"openTime":"06:00","closeTime":"06:00"},{"dayOfWeek":5,"openTime":"06:00","closeTime":"06:00"},
            {"dayOfWeek":6,"openTime":"06:00","closeTime":"06:00"}]}""";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private String ownerToken;
    private String otherOwnerToken;
    private String userToken;
    private UUID ownerId;
    private UUID bar;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("TRUNCATE event_rsvps, events_and_promos, checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        ownerId = userId("dono", "ESTABLISHMENT_OWNER");
        ownerToken = login("dono");
        userId("outro", "ESTABLISHMENT_OWNER");
        otherOwnerToken = login("outro");
        userId("ana", "USER");
        userToken = login("ana");
        bar = place("bar-do-ze", ownerId, "ACTIVE");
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

    private void sendChat(UUID place, int expectedStatus) throws Exception {
        call(post("/api/establishments/{id}/chat/messages", place), ownerToken, "{\"content\":\"oi\"}")
                .andExpect(status().is(expectedStatus));
    }

    private LocalDate currentNight(UUID place) throws Exception {
        String body = mvc.perform(get("/api/establishments/{id}", place)).andReturn().getResponse().getContentAsString();
        return LocalDate.parse(json.readTree(body).at("/status/operationalDate").asText());
    }

    // --- RBAC e posse ----------------------------------------------------------------------------------------

    @Test
    void userComumEOutroDonoSaoBloqueadosEmTodosOsEndpointsDoPainel() throws Exception {
        UUID doOutro = place("bar-do-outro", UUID.fromString(jdbc.queryForObject("SELECT id::text FROM users WHERE username = 'outro'", String.class)), "ACTIVE");
        UUID ev = UUID.randomUUID();
        String patchBody = "{\"name\":\"Hackeado\"}";
        String ovBody = "{\"date\":\"" + LocalDate.now().plusDays(3) + "\",\"closed\":true}";
        String evBody = "{\"title\":\"X\",\"type\":\"EVENT\",\"startsAt\":\"" + LocalDateTime.now(SP).plusDays(2).withNano(0) + "\"}";

        // Anônimo: 401. USER: 403 FORBIDDEN (nem chega ao serviço).
        call(get("/api/owner/establishments"), null, null).andExpect(status().isUnauthorized());
        for (String token : new String[] {userToken}) {
            call(get("/api/owner/establishments"), token, null).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
            call(get(url(bar, "")), token, null).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
            call(patch(url(bar, "")), token, patchBody).andExpect(status().isForbidden());
            call(put(url(bar, "/hours")), token, ALL_DAYS_24H).andExpect(status().isForbidden());
            call(get(url(bar, "/overrides")), token, null).andExpect(status().isForbidden());
            call(post(url(bar, "/overrides")), token, ovBody).andExpect(status().isForbidden());
            call(delete(url(bar, "/overrides/" + LocalDate.now())), token, null).andExpect(status().isForbidden());
            call(get(url(bar, "/events")), token, null).andExpect(status().isForbidden());
            call(post(url(bar, "/events")), token, evBody).andExpect(status().isForbidden());
            call(delete(url(bar, "/events/" + ev)), token, null).andExpect(status().isForbidden());
        }
        // Outro dono: mesma rota, mas o local não é dele → 403 FORBIDDEN (e nada muda).
        call(get(url(bar, "")), otherOwnerToken, null).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        call(patch(url(bar, "")), otherOwnerToken, patchBody).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        call(put(url(bar, "/hours")), otherOwnerToken, ALL_DAYS_24H).andExpect(status().isForbidden());
        call(get(url(bar, "/overrides")), otherOwnerToken, null).andExpect(status().isForbidden());
        call(post(url(bar, "/overrides")), otherOwnerToken, ovBody).andExpect(status().isForbidden());
        call(delete(url(bar, "/overrides/" + LocalDate.now())), otherOwnerToken, null).andExpect(status().isForbidden());
        call(get(url(bar, "/events")), otherOwnerToken, null).andExpect(status().isForbidden());
        call(post(url(bar, "/events")), otherOwnerToken, evBody).andExpect(status().isForbidden());
        call(delete(url(bar, "/events/" + ev)), otherOwnerToken, null).andExpect(status().isForbidden());
        // Local inexistente: 404.
        call(get(url(UUID.randomUUID(), "")), ownerToken, null).andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT name FROM establishments WHERE id = ?", String.class, bar)).isEqualTo("bar-do-ze");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM establishment_regular_hours", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events_and_promos", Integer.class)).isZero();
        assertThat(doOutro).isNotNull();
    }

    @Test
    void assinaturaInativaPermiteLerMasBloqueiaTodasAsAlteracoes() throws Exception {
        UUID vencido = place("bar-vencido", ownerId, "PAST_DUE");
        UUID cancelado = place("bar-cancelado", ownerId, "CANCELED");
        String ov = "{\"date\":\"" + LocalDate.now().plusDays(3) + "\",\"closed\":true}";
        String ev = "{\"title\":\"X\",\"type\":\"EVENT\",\"startsAt\":\"" + LocalDateTime.now(SP).plusDays(2).withNano(0) + "\"}";

        for (UUID id : new UUID[] {vencido, cancelado}) {
            call(get(url(id, "")), ownerToken, null).andExpect(status().isOk()).andExpect(jsonPath("$.manageable").value(false));
            call(get(url(id, "/overrides")), ownerToken, null).andExpect(status().isOk());
            call(get(url(id, "/events")), ownerToken, null).andExpect(status().isOk());
            for (ResultActions r : new ResultActions[] {
                    call(patch(url(id, "")), ownerToken, "{\"name\":\"X\"}"),
                    call(put(url(id, "/hours")), ownerToken, ALL_DAYS_24H),
                    call(post(url(id, "/overrides")), ownerToken, ov),
                    call(delete(url(id, "/overrides/" + LocalDate.now())), ownerToken, null),
                    call(post(url(id, "/events")), ownerToken, ev),
                    call(delete(url(id, "/events/" + UUID.randomUUID())), ownerToken, null)}) {
                r.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SUBSCRIPTION_INACTIVE"));
            }
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM establishment_regular_hours", Integer.class)).isZero();
    }

    // --- leitura ---------------------------------------------------------------------------------------------

    @Test
    void listaSoOsLocaisDoDonoComStatusCheckinsDaNoiteEEventosVigentes() throws Exception {
        place("bar-do-outro", UUID.fromString(jdbc.queryForObject("SELECT id::text FROM users WHERE username = 'outro'", String.class)), "ACTIVE");
        place("bar-vencido", ownerId, "PAST_DUE");
        call(put(url(bar, "/hours")), ownerToken, ALL_DAYS_24H).andExpect(status().isOk());
        LocalDate night = currentNight(bar);
        for (int i = 0; i < 2; i++) {
            UUID u = UUID.randomUUID();
            jdbc.update("INSERT INTO users (id, name, username, email) VALUES (?, 'P', ?, ?)", u, "pessoa" + i, "p" + i + "@x.com");
            jdbc.update("INSERT INTO checkins (user_id, establishment_id, operational_date, is_anonymous) VALUES (?, ?, ?, ?)", u, bar, night, i == 1);
        }
        jdbc.update("INSERT INTO events_and_promos (establishment_id, title, type, starts_at, ends_at) VALUES (?, 'Vigente', 'EVENT', now() + interval '1 hour', now() + interval '3 hours')", bar);
        jdbc.update("INSERT INTO events_and_promos (establishment_id, title, type, starts_at, ends_at) VALUES (?, 'Encerrado', 'EVENT', now() - interval '5 hours', now() - interval '3 hours')", bar);

        call(get("/api/owner/establishments"), ownerToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].name").value("bar-do-ze"))
                .andExpect(jsonPath("$.items[0].status.open").value(true))
                .andExpect(jsonPath("$.items[0].checkinsTonight").value(2))
                .andExpect(jsonPath("$.items[0].currentEvents").value(1))
                .andExpect(jsonPath("$.items[0].subscriptionStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.items[1].name").value("bar-vencido"))
                .andExpect(jsonPath("$.items[1].subscriptionStatus").value("PAST_DUE"))
                .andExpect(jsonPath("$.items[1].status.open").value(false));
    }

    // --- perfil ----------------------------------------------------------------------------------------------

    @Test
    void editaPerfilParcialmenteERefleteNaPaginaPublica() throws Exception {
        call(patch(url(bar, "")), ownerToken, """
                {"name":"Bar do Zé Reformado","description":"Agora com varanda","neighborhood":"Recife Antigo",
                 "menuUrl":"https://exemplo.com/menu","instagramHandle":"@bardoze","ambienceTags":["agitado","musica_ao_vivo"],
                 "category":"live_music","timezone":"America/Recife"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Bar do Zé Reformado"))
                .andExpect(jsonPath("$.slug").value("bar-do-ze"))             // slug não muda
                .andExpect(jsonPath("$.category").value("LIVE_MUSIC"))
                .andExpect(jsonPath("$.instagramHandle").value("bardoze"))
                .andExpect(jsonPath("$.manageable").value(true));

        mvc.perform(get("/api/establishments/{id}", bar))
                .andExpect(jsonPath("$.name").value("Bar do Zé Reformado"))
                .andExpect(jsonPath("$.neighborhood").value("Recife Antigo"))
                .andExpect(jsonPath("$.menuUrl").value("https://exemplo.com/menu"))
                .andExpect(jsonPath("$.timezone").value("America/Recife"))
                .andExpect(jsonPath("$.ambienceTags[1]").value("musica_ao_vivo"));

        // Patch parcial mantém o resto; texto vazio limpa o opcional.
        call(patch(url(bar, "")), ownerToken, "{\"menuUrl\":\"\",\"ambienceTags\":[]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.menuUrl").doesNotExist())
                .andExpect(jsonPath("$.ambienceTags.length()").value(0))
                .andExpect(jsonPath("$.name").value("Bar do Zé Reformado"))
                .andExpect(jsonPath("$.description").value("Agora com varanda"));

        call(patch(url(bar, "")), ownerToken, "{\"timezone\":\"+03:00\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TIMEZONE"));
        call(patch(url(bar, "")), ownerToken, "{\"menuUrl\":\"javascript:alert(1)\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_URL"));
        call(patch(url(bar, "")), ownerToken, "{\"category\":\"CASSINO\"}").andExpect(status().isBadRequest());
        call(patch(url(bar, "")), ownerToken, "{\"name\":\"" + "x".repeat(121) + "\"}").andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT timezone FROM establishments WHERE id = ?", String.class, bar)).isEqualTo("America/Recife");
    }

    // --- horários e exceções refletindo no chat -------------------------------------------------------------

    @Test
    void gradeDeHorariosAbreEFechaOChatImediatamente() throws Exception {
        sendChat(bar, 403); // sem grade = fechado

        call(put(url(bar, "/hours")), ownerToken, ALL_DAYS_24H)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regularHours.length()").value(7))
                .andExpect(jsonPath("$.regularHours[3].closesNextDay").value(true))   // 06:00 -> 06:00
                .andExpect(jsonPath("$.status.open").value(true));
        sendChat(bar, 201);

        // Substitui: só domingo aberto 10:00-18:00 (mesma noite) → os outros dias passam a fechados.
        call(put(url(bar, "/hours")), ownerToken, """
                {"days":[{"dayOfWeek":0,"openTime":"10:00","closeTime":"18:00"},{"dayOfWeek":1,"closed":true}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regularHours[0].closesNextDay").value(false))
                .andExpect(jsonPath("$.regularHours[2].closed").value(true));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM establishment_regular_hours WHERE establishment_id = ?", Integer.class, bar)).isEqualTo(2);

        call(put(url(bar, "/hours")), ownerToken, "{\"days\":[]}").andExpect(status().isOk()).andExpect(jsonPath("$.status.open").value(false));
        sendChat(bar, 403);

        // Validações: nada é alterado em caso de erro.
        call(put(url(bar, "/hours")), ownerToken, ALL_DAYS_24H).andExpect(status().isOk());
        call(put(url(bar, "/hours")), ownerToken, "{\"days\":[{\"dayOfWeek\":2,\"openTime\":\"18:00\",\"closeTime\":\"02:00\",\"closesNextDay\":false}]}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_HOURS"));
        call(put(url(bar, "/hours")), ownerToken, "{\"days\":[{\"dayOfWeek\":2,\"openTime\":\"18:00\",\"closeTime\":\"22:00\"},{\"dayOfWeek\":2,\"closed\":true}]}")
                .andExpect(status().isBadRequest());
        call(put(url(bar, "/hours")), ownerToken, "{\"days\":[{\"dayOfWeek\":9,\"closed\":true}]}").andExpect(status().isBadRequest());
        call(put(url(bar, "/hours")), ownerToken, "{\"days\":[{\"dayOfWeek\":2}]}").andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM establishment_regular_hours WHERE establishment_id = ?", Integer.class, bar)).isEqualTo(7);
        sendChat(bar, 201);
    }

    @Test
    void excecaoPorDataFechaAEstendeEApareceNoBannerDaPaginaPublica() throws Exception {
        call(put(url(bar, "/hours")), ownerToken, ALL_DAYS_24H).andExpect(status().isOk());
        LocalDate night = currentNight(bar);

        // Fechar a noite inteira (evento privado): chat bloqueado e banner na página pública.
        call(post(url(bar, "/overrides")), ownerToken, "{\"date\":\"%s\",\"closed\":true,\"reason\":\"Evento privado\"}".formatted(night))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.closed").value(true))
                .andExpect(jsonPath("$.reason").value("Evento privado"));
        sendChat(bar, 403);
        mvc.perform(get("/api/establishments/{id}", bar))
                .andExpect(jsonPath("$.status.open").value(false))
                .andExpect(jsonPath("$.tonightOverride.reason").value("Evento privado"))
                .andExpect(jsonPath("$.tonightOverride.closed").value(true));

        // Mesma data de novo = atualiza (200), agora com horário especial 00:00 → 23:59 e motivo.
        call(post(url(bar, "/overrides")), ownerToken, "{\"date\":\"%s\",\"closed\":false,\"openTime\":\"06:00\",\"closeTime\":\"05:00\",\"reason\":\"Especial DJ Areia\"}".formatted(night))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closesNextDay").value(true));
        sendChat(bar, 201);
        mvc.perform(get("/api/establishments/{id}", bar))
                .andExpect(jsonPath("$.tonightOverride.reason").value("Especial DJ Areia"))
                .andExpect(jsonPath("$.status.source").value("OVERRIDE"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM establishment_hour_overrides", Integer.class)).isEqualTo(1);

        call(get(url(bar, "/overrides")), ownerToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].date").value(night.toString()));

        // Remover volta ao padrão (24h aberto); remover de novo é idempotente.
        call(delete(url(bar, "/overrides/" + night)), ownerToken, null).andExpect(status().isNoContent());
        call(delete(url(bar, "/overrides/" + night)), ownerToken, null).andExpect(status().isNoContent());
        mvc.perform(get("/api/establishments/{id}", bar)).andExpect(jsonPath("$.tonightOverride").doesNotExist());
        sendChat(bar, 201);

        // Validações.
        call(post(url(bar, "/overrides")), ownerToken, "{\"date\":\"%s\",\"closed\":true}".formatted(LocalDate.now().minusDays(30)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_DATE"));
        call(post(url(bar, "/overrides")), ownerToken, "{\"date\":\"%s\",\"closed\":false,\"openTime\":\"22:00\"}".formatted(night.plusDays(2)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_HOURS"));
        call(post(url(bar, "/overrides")), ownerToken, "{\"closed\":true}").andExpect(status().isBadRequest());
    }

    // --- eventos ---------------------------------------------------------------------------------------------

    @Test
    void criaEventoNoFusoDoLocalApareceNaAgendaEDescobertaERemoveComRsvps() throws Exception {
        LocalDateTime start = LocalDateTime.now(SP).plusDays(2).withNano(0).withSecond(0);
        String body = call(post(url(bar, "/events")), ownerToken, """
                {"title":"  Noite do Samba ","description":"Roda de samba","type":"LINEUP","startsAt":"%s","endsAt":"%s",
                 "bannerUrl":"https://exemplo.com/banner.jpg"}""".formatted(start, start.plusHours(4)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Noite do Samba"))
                .andExpect(jsonPath("$.type").value("LINEUP"))
                .andExpect(jsonPath("$.startsAt").value(org.hamcrest.Matchers.endsWith("-03:00")))
                .andReturn().getResponse().getContentAsString();
        UUID eventId = UUID.fromString(json.readTree(body).get("id").asText());
        // O horário de parede enviado é o do fuso do local (São Paulo = UTC-3).
        assertThat(jdbc.queryForObject("SELECT (starts_at AT TIME ZONE 'America/Sao_Paulo')::text FROM events_and_promos WHERE id = ?", String.class, eventId))
                .startsWith(start.toLocalDate().toString());

        mvc.perform(get("/api/establishments/{id}/events", bar)).andExpect(jsonPath("$.items[0].title").value("Noite do Samba"));
        mvc.perform(get("/api/establishments")).andExpect(jsonPath("$.items[0].featuredEvent.title").value("Noite do Samba"));
        call(get(url(bar, "/events")), ownerToken, null).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1));

        jdbc.update("INSERT INTO event_rsvps (event_id, user_id, status) VALUES (?, ?, 'CONFIRMED')", eventId, ownerId);
        // Evento de outro local do mesmo dono não é apagável pela rota deste local.
        UUID segundo = place("segundo-bar", ownerId, "ACTIVE");
        call(delete(url(segundo, "/events/" + eventId)), ownerToken, null).andExpect(status().isNotFound());
        call(delete(url(bar, "/events/" + eventId)), otherOwnerToken, null).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events_and_promos", Integer.class)).isEqualTo(1);

        call(delete(url(bar, "/events/" + eventId)), ownerToken, null).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events_and_promos", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM event_rsvps", Integer.class)).isZero(); // cascade
        call(delete(url(bar, "/events/" + eventId)), ownerToken, null).andExpect(status().isNotFound());
    }

    @Test
    void validaDatasTipoEBannerDoEvento() throws Exception {
        LocalDateTime future = LocalDateTime.now(SP).plusDays(2).withNano(0);
        String base = "\"title\":\"X\",\"type\":\"EVENT\"";

        call(post(url(bar, "/events")), ownerToken, "{%s,\"startsAt\":\"%s\",\"endsAt\":\"%s\"}".formatted(base, future, future.minusHours(1)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        call(post(url(bar, "/events")), ownerToken, "{%s,\"startsAt\":\"%s\"}".formatted(base, LocalDateTime.now(SP).minusDays(2).withNano(0)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("EVENT_IN_PAST"));
        call(post(url(bar, "/events")), ownerToken, "{%s,\"startsAt\":\"%s\"}".formatted(base, future.plusYears(2)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        call(post(url(bar, "/events")), ownerToken, "{\"title\":\"X\",\"type\":\"FESTA\",\"startsAt\":\"%s\"}".formatted(future))
                .andExpect(status().isBadRequest());
        call(post(url(bar, "/events")), ownerToken, "{\"title\":\"  \",\"type\":\"EVENT\",\"startsAt\":\"%s\"}".formatted(future))
                .andExpect(status().isBadRequest());
        call(post(url(bar, "/events")), ownerToken, "{%s,\"startsAt\":\"%s\",\"bannerUrl\":\"javascript:alert(1)\"}".formatted(base, future))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_URL"));
        call(post(url(bar, "/events")), ownerToken, "{%s}".formatted(base)).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events_and_promos", Integer.class)).isZero();
    }
}
