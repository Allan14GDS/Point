package com.point.api.seed;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Seed do profile local contra PostgreSQL real (container próprio: não toca no banco de desenvolvimento). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Testcontainers(disabledWithoutDocker = true)
class LocalDataSeederIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        // application-local.yml aponta para localhost:5432; aqui o container tem prioridade.
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private LocalDataSeeder seeder;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MockMvc mvc;

    @Test
    void populaExemplosIdempotenteECoerenteComAApi() throws Exception {
        // O runner já rodou no boot; rodar de novo não duplica nada.
        seeder.run(mock(ApplicationArguments.class));

        assertThat(count("establishments")).isEqualTo(7);
        assertThat(count("users")).isEqualTo(12);
        assertThat(count("establishment_hour_overrides")).isEqualTo(1);
        assertThat(count("chat_messages")).isEqualTo(24);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM establishment_hour_overrides WHERE reason = 'Especial DJ Areia'", Integer.class))
                .isEqualTo(1);

        // 100% Guarapari - ES, fuso America/Sao_Paulo, sem sobras do cenário antigo.
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM establishments WHERE city = 'Guarapari' AND state = 'ES' AND timezone = 'America/Sao_Paulo'",
                Integer.class)).isEqualTo(7);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM establishments WHERE slug IN ('bar-do-ze','pista-24h','lounge-intimista','boteco-inadimplente')",
                Integer.class)).isZero();

        // Quiosque (PAST_DUE) fica fora da vitrine; Bar da Praia e Bistrô (24h no seed) estão sempre abertos.
        mvc.perform(get("/api/establishments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(6))
                .andExpect(jsonPath("$.items[?(@.status.open == true)]").value(org.hamcrest.Matchers.hasSize(org.hamcrest.Matchers.greaterThanOrEqualTo(4))))
                .andExpect(jsonPath("$.items[?(@.slug == 'bar-da-praia')].status.open").value(true))
                .andExpect(jsonPath("$.items[?(@.slug == 'bistro-da-orla')].status.open").value(true))
                .andExpect(jsonPath("$.items[?(@.slug == 'quiosque-atlantico')]").isEmpty());
        // Movimento: Bar alto (9), Bacutia e Castanheiras moderado (5/4), Bistrô e Mirante tranquilos (2/1).
        mvc.perform(get("/api/establishments"))
                .andExpect(jsonPath("$.items[?(@.slug == 'bar-da-praia')].checkinCount").value(9))
                .andExpect(jsonPath("$.items[?(@.slug == 'bacutia-beach-club')].checkinCount").value(5))
                .andExpect(jsonPath("$.items[?(@.slug == 'castanheiras-pub')].checkinCount").value(4))
                .andExpect(jsonPath("$.items[?(@.slug == 'bistro-da-orla')].checkinCount").value(2))
                .andExpect(jsonPath("$.items[?(@.slug == 'mirante-lounge')].checkinCount").value(1));
        assertThat(count("checkins")).isEqualTo(21);

        // Painel B2B: o dono de teste tem 2+ points ativos (ACTIVE/TRIAL) para usar logo após o login.
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM establishments e JOIN users u ON u.id = e.owner_id
                WHERE u.email = 'dono@point.local' AND u.role = 'ESTABLISHMENT_OWNER'
                  AND e.subscription_status IN ('ACTIVE', 'TRIAL')""", Integer.class)).isGreaterThanOrEqualTo(2);

        // Agenda: 12 eventos/promos vigentes, RSVPs dos usuários de teste e Ana sem nenhum.
        assertThat(count("events_and_promos")).isEqualTo(12);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events_and_promos WHERE COALESCE(ends_at, starts_at) < now()",
                Integer.class)).isZero();
        assertThat(count("event_rsvps")).isEqualTo(45);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM event_rsvps r JOIN users u ON u.id = r.user_id WHERE u.username = 'ana_local'",
                Integer.class)).isZero();
        String bar = jdbc.queryForObject("SELECT id::text FROM establishments WHERE slug = 'bar-da-praia'", String.class);
        mvc.perform(get("/api/establishments/{id}/events", bar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3));
        mvc.perform(get("/api/establishments"))
                .andExpect(jsonPath("$.items[?(@.slug == 'bar-da-praia')].featuredEvent.id").isNotEmpty());

        // Agenda da cidade: os 12 eventos, só de locais ativos; as abas Hoje e Amanhã sempre têm programação.
        mvc.perform(get("/api/events").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(12))
                .andExpect(jsonPath("$.items[?(@.establishmentName == 'Quiosque Atlântico')]").isEmpty())
                .andExpect(jsonPath("$.items[?(@.title == 'Jantar acústico')].establishmentName").value("Bistrô da Orla"));
        mvc.perform(get("/api/events").param("window", "TODAY"))
                .andExpect(jsonPath("$.items[?(@.title == 'Música ao vivo')]").isNotEmpty());
        mvc.perform(get("/api/events").param("window", "TOMORROW"))
                .andExpect(jsonPath("$.items[?(@.title == 'Jantar acústico')]").isNotEmpty());

        // Bairro e cardápio semeados; vibes e legendas nos check-ins; Ana continua livre para testar.
        assertThat(jdbc.queryForObject("SELECT neighborhood FROM establishments WHERE slug = 'bar-da-praia'", String.class))
                .isEqualTo("Praia do Morro");
        assertThat(jdbc.queryForObject("SELECT menu_url FROM establishments WHERE slug = 'bar-da-praia'", String.class))
                .isNotBlank();
        assertThat(jdbc.queryForObject("SELECT menu_url FROM establishments WHERE slug = 'bistro-da-orla'", String.class))
                .isNotBlank();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM checkins WHERE caption IS NOT NULL", Integer.class))
                .isGreaterThanOrEqualTo(15);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM checkins c JOIN users u ON u.id = c.user_id WHERE u.username = 'ana_local'",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM chat_messages m JOIN users u ON u.id = m.user_id WHERE u.username = 'ana_local'",
                Integer.class)).isZero();
        // Conversas: Bar 8, Bacutia 6, Castanheiras 5, Bistrô 5.
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM chat_messages m JOIN establishments e ON e.id = m.establishment_id
                WHERE e.slug = 'bacutia-beach-club'""", Integer.class)).isEqualTo(6);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM chat_messages m JOIN establishments e ON e.id = m.establishment_id
                WHERE e.slug = 'castanheiras-pub'""", Integer.class)).isEqualTo(5);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM chat_messages m JOIN establishments e ON e.id = m.establishment_id
                WHERE e.slug = 'bistro-da-orla'""", Integer.class)).isEqualTo(5);

        mvc.perform(get("/api/establishments/{id}/chat/messages", bar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(8));
        mvc.perform(get("/api/establishments/{id}/checkins", bar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(9))
                .andExpect(jsonPath("$.anonymousCount").value(3))
                .andExpect(jsonPath("$.items.length()").value(6))
                .andExpect(jsonPath("$.topVibes[0].tag").value("animado"));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }
}
