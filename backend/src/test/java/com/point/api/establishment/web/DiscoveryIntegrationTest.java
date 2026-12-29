package com.point.api.establishment.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Descoberta contra PostgreSQL real: filtros, ordenação por movimento e página do point. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.cors.allowed-origins=http://localhost:5173"
})
class DiscoveryIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private UUID owner;

    @BeforeEach
    void setUp() {
        jdbc.update("TRUNCATE checkins, chat_messages, establishment_regular_hours, establishment_hour_overrides, establishments, users CASCADE");
        owner = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, name, username, email) VALUES (?, 'Dono', 'dono', 'dono@x.com')", owner);
    }

    private UUID place(String name, String category, String neighborhood, String city, boolean open) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, address, neighborhood, city, state, latitude, longitude)
                VALUES (?, ?, ?, ?, ?, 2, 'Rua A, 1', ?, ?, 'PE', -8.05, -34.9)""",
                id, owner, name, slug(name), category, neighborhood, city);
        if (open) { // 24h: aberto a qualquer momento
            for (int dow = 0; dow < 7; dow++) {
                jdbc.update("""
                        INSERT INTO establishment_regular_hours (establishment_id, day_of_week, open_time, close_time, closes_next_day)
                        VALUES (?, ?, '06:00', '06:00', true)""", id, dow);
            }
        }
        return id;
    }

    private static String slug(String name) {
        return java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    private LocalDate night(UUID place) throws Exception {
        String body = mvc.perform(get("/api/establishments/{id}", place)).andReturn().getResponse().getContentAsString();
        return LocalDate.parse(json.readTree(body).at("/status/operationalDate").asText());
    }

    private void checkIns(UUID place, int n) throws Exception {
        LocalDate night = night(place);
        for (int i = 0; i < n; i++) {
            UUID user = UUID.randomUUID();
            jdbc.update("INSERT INTO users (id, name, username, email) VALUES (?, 'P', ?, ?)", user,
                    "p" + user.toString().substring(0, 8), user + "@x.com");
            jdbc.update("INSERT INTO checkins (user_id, establishment_id, operational_date) VALUES (?, ?, ?)", user, place, night);
        }
    }

    private List<String> names(String... params) throws Exception {
        var req = get("/api/establishments");
        for (int i = 0; i < params.length; i += 2) {
            req.param(params[i], params[i + 1]);
        }
        JsonNode items = json.readTree(mvc.perform(req).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString()).get("items");
        List<String> out = new ArrayList<>();
        items.forEach(n -> out.add(n.get("name").asText()));
        return out;
    }

    @Test
    void ordenaAbertosPrimeiroDepoisMaisCheckinsDepoisNome() throws Exception {
        place("Alfa Fechado", "BAR", null, "Recife", false);
        place("Beta Aberto", "BAR", null, "Recife", true);
        UUID gama = place("Gama Aberto", "BAR", null, "Recife", true);
        UUID delta = place("Delta Aberto", "BAR", null, "Recife", true);
        place("Épsilon Aberto", "BAR", null, "Recife", true);
        checkIns(gama, 3);
        checkIns(delta, 1);

        assertThat(names()).containsExactly("Gama Aberto", "Delta Aberto", "Beta Aberto", "Épsilon Aberto", "Alfa Fechado");
        assertThat(names("openNow", "true")).containsExactly("Gama Aberto", "Delta Aberto", "Beta Aberto", "Épsilon Aberto");

        // Paginação aplicada depois da ordenação.
        mvc.perform(get("/api/establishments").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items[0].name").value("Beta Aberto"))
                .andExpect(jsonPath("$.items[1].name").value("Épsilon Aberto"))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get("/api/establishments").param("size", "2").param("page", "2"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void filtraPorTextoSemDiferenciarCaixaEPorCategoria() throws Exception {
        place("Bar do Zé", "BAR", "Recife Antigo", "Recife", true);
        place("Pista Central", "NIGHTCLUB", "Boa Viagem", "Recife", true);
        place("Lounge 100%", "LOUNGE", "Consolação", "São Paulo", true);

        assertThat(names("q", "ZÉ")).containsExactly("Bar do Zé");              // nome
        assertThat(names("q", "boa viagem")).containsExactly("Pista Central");  // bairro
        assertThat(names("q", "são paulo")).containsExactly("Lounge 100%");     // cidade
        assertThat(names("q", "100%")).containsExactly("Lounge 100%");          // % é literal
        assertThat(names("q", "%")).containsExactly("Lounge 100%");
        assertThat(names("q", "_")).isEmpty();                                  // _ não é curinga
        assertThat(names("category", "nightclub")).containsExactly("Pista Central");
        assertThat(names("category", "BAR", "q", "recife")).containsExactly("Bar do Zé");
        assertThat(names("q", "   ")).hasSize(3);                               // em branco = sem filtro

        mvc.perform(get("/api/establishments").param("category", "CASSINO"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_CATEGORY"));
        mvc.perform(get("/api/establishments").param("q", "x".repeat(81)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUERY"));
    }

    @Test
    void assinaturasInativasContinuamForaMesmoComFiltro() throws Exception {
        UUID vencido = place("Bar Vencido", "BAR", null, "Recife", true);
        jdbc.update("UPDATE establishments SET subscription_status = 'PAST_DUE' WHERE id = ?", vencido);

        assertThat(names("q", "vencido")).isEmpty();
    }

    @Test
    void paginaDoPointTrazGradeSemanalExcecaoDaNoiteEDadosExtras() throws Exception {
        UUID bar = place("Bar do Zé", "BAR", "Recife Antigo", "Recife", false);
        jdbc.update("UPDATE establishments SET menu_url = 'https://exemplo.com/menu', ambience_tags = '[\"agitado\"]'::jsonb, timezone = 'America/Recife' WHERE id = ?", bar);
        jdbc.update("INSERT INTO establishment_regular_hours (establishment_id, day_of_week, open_time, close_time, closes_next_day) VALUES (?, 5, '18:00', '02:00', true)", bar);
        jdbc.update("INSERT INTO establishment_regular_hours (establishment_id, day_of_week, is_closed) VALUES (?, 1, true)", bar);
        // A exceção só aparece quando é a da noite operacional vigente.
        LocalDate tonight = night(bar);
        jdbc.update("INSERT INTO establishment_hour_overrides (establishment_id, override_date, open_time, close_time, closes_next_day, reason) VALUES (?, ?, '18:00', '05:00', true, 'Especial DJ Areia')", bar, tonight);
        jdbc.update("INSERT INTO establishment_hour_overrides (establishment_id, override_date, is_closed, reason) VALUES (?, ?, true, 'outra noite')", bar, tonight.plusDays(3));

        mvc.perform(get("/api/establishments/{id}", bar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.neighborhood").value("Recife Antigo"))
                .andExpect(jsonPath("$.menuUrl").value("https://exemplo.com/menu"))
                .andExpect(jsonPath("$.ambienceTags[0]").value("agitado"))
                .andExpect(jsonPath("$.timezone").value("America/Recife"))
                .andExpect(jsonPath("$.regularHours.length()").value(7))
                .andExpect(jsonPath("$.regularHours[5].closed").value(false))
                .andExpect(jsonPath("$.regularHours[5].openTime").value("18:00:00"))
                .andExpect(jsonPath("$.regularHours[5].closesNextDay").value(true))
                .andExpect(jsonPath("$.regularHours[1].closed").value(true))   // linha is_closed
                .andExpect(jsonPath("$.regularHours[3].closed").value(true))   // sem linha = fechado
                .andExpect(jsonPath("$.tonightOverride.reason").value("Especial DJ Areia"))
                .andExpect(jsonPath("$.tonightOverride.closed").value(false))
                .andExpect(jsonPath("$.tonightOverride.closeTime").value("05:00:00"));
    }

    @Test
    void paginaSemExcecaoDevolveNulo() throws Exception {
        UUID bar = place("Bar Simples", "BAR", null, "Recife", true);

        mvc.perform(get("/api/establishments/{id}", bar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tonightOverride").doesNotExist())
                .andExpect(jsonPath("$.menuUrl").doesNotExist());
    }

    private void setState(UUID place, String state) {
        jdbc.update("UPDATE establishments SET state = ? WHERE id = ?", state, place);
    }

    @Test
    void filtraPorCidadeAntesDaPaginacao() throws Exception {
        // Na ordem global (nome), os de Recife ocupam as primeiras páginas inteiras.
        for (String name : List.of("A1", "A2", "A3")) {
            place(name, "BAR", null, "Recife", true);
        }
        for (String name : List.of("Z1", "Z2", "Z3")) {
            place(name, "BAR", null, "Guarapari", true);
        }

        mvc.perform(get("/api/establishments").param("city", "Guarapari").param("size", "2"))
                .andExpect(jsonPath("$.items[*].name", contains("Z1", "Z2")))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get("/api/establishments").param("city", "Guarapari").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items[*].name", contains("Z3")))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void cidadeEhIgualdadeIgnorandoAcentosCaixaEEspacos() throws Exception {
        place("Sampa A", "BAR", null, "São Paulo", true);
        UUID sampaB = place("Sampa B", "BAR", null, "  SAO   PAULO ", true);
        setState(sampaB, "SP");
        place("Vizinho", "BAR", null, "São Paulo do Potengi", true);
        place("Interior", "BAR", null, "Conceição da Barra", true);

        for (String typed : List.of("São Paulo", "sao paulo", "  SÃO \t PAULO  ",
                java.text.Normalizer.normalize("São Paulo", java.text.Normalizer.Form.NFD))) {
            assertThat(names("city", typed)).as(typed).containsExactly("Sampa A", "Sampa B");
        }
        assertThat(names("city", "conceicao da barra")).containsExactly("Interior");
        assertThat(names("city", "CONCEIÇÃO DA BARRA")).containsExactly("Interior");
        assertThat(names("city", "Paulo")).isEmpty();      // igualdade, não "contém"
        assertThat(names("city", "Vila Velha")).isEmpty();
        assertThat(names("city", "   ")).hasSize(4);       // em branco = sem filtro
    }

    @Test
    void estadoSeparaCidadesHomonimasEFuncionaSozinho() throws Exception {
        UUID es = place("Capixaba", "BAR", null, "Vitória", true);
        setState(es, "ES");
        UUID ba = place("Baiano", "BAR", null, "Vitória", true);
        setState(ba, "BA");
        place("Pernambucano", "BAR", null, "Recife", true);

        assertThat(names("city", "vitoria")).containsExactly("Baiano", "Capixaba");
        assertThat(names("city", "vitoria", "state", "es")).containsExactly("Capixaba");
        assertThat(names("city", "Vitória", "state", "BA")).containsExactly("Baiano");
        assertThat(names("state", "pe")).containsExactly("Pernambucano");
        assertThat(names("state", "  ")).hasSize(3);
    }

    @Test
    void curingasNaoTemEfeitoNaCidade() throws Exception {
        place("Bar", "BAR", null, "Recife", true);

        assertThat(names("city", "%")).isEmpty();
        assertThat(names("city", "Rec%")).isEmpty();
        assertThat(names("city", "Recif_")).isEmpty();
    }

    @Test
    void cidadeCombinaComOsDemaisFiltrosEExigeAssinatura() throws Exception {
        place("Bar Aberto", "BAR", null, "Guarapari", true);
        place("Bar Fechado", "BAR", null, "Guarapari", false);
        place("Pub Aberto", "PUB", null, "Guarapari", true);
        place("Bar de Fora", "BAR", null, "Recife", true);
        UUID vencido = place("Bar Vencido", "BAR", null, "Guarapari", true);
        jdbc.update("UPDATE establishments SET subscription_status = 'PAST_DUE' WHERE id = ?", vencido);

        assertThat(names("city", "Guarapari")).containsExactly("Bar Aberto", "Pub Aberto", "Bar Fechado");
        assertThat(names("city", "Guarapari", "q", "bar")).containsExactly("Bar Aberto", "Bar Fechado");
        assertThat(names("city", "Guarapari", "category", "BAR", "openNow", "true")).containsExactly("Bar Aberto");
    }

    @Test
    void cidadeOuEstadoInvalidosDevolvem400() throws Exception {
        mvc.perform(get("/api/establishments").param("city", "x".repeat(101)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_CITY"));
        assertThat(names("city", "x".repeat(100))).isEmpty();
        for (String state : List.of("E", "ESP", "E1", "%%")) {
            mvc.perform(get("/api/establishments").param("state", state))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_STATE"));
        }
    }
}
