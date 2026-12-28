package com.point.api.seed;

import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Dados de exemplo para testes locais. Existe SOMENTE no profile {@code local} (nunca em produção).
 * Idempotente: cada estabelecimento é identificado pelo slug e só é criado (com horários e mensagens)
 * se ainda não existir. Usuários de exemplo têm a senha {@value #PASSWORD}.
 */
@Component
@Profile("local")
public class LocalDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalDataSeeder.class);

    static final String PASSWORD = "point-local-123";

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final EstablishmentRepository establishmentRepository;
    private final OperatingHoursService operatingHoursService;
    private final Clock clock;

    public LocalDataSeeder(JdbcTemplate jdbc, PasswordEncoder passwordEncoder,
                           EstablishmentRepository establishmentRepository,
                           OperatingHoursService operatingHoursService, Clock clock) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.establishmentRepository = establishmentRepository;
        this.operatingHoursService = operatingHoursService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Instant now = clock.instant();
        String hash = passwordEncoder.encode(PASSWORD);
        UUID owner = user("Dona Point", "dono_local", "dono@point.local", "ESTABLISHMENT_OWNER", hash);
        UUID ana = user("Ana Souza", "ana_local", "ana@point.local", "USER", hash); // fica livre p/ testar check-in
        UUID beto = user("Beto Lima", "beto_local", "beto@point.local", "USER", hash);
        UUID carla = user("Carla Dias", "carla_local", "carla@point.local", "USER", hash);
        UUID davi = user("Davi Rocha", "davi_local", "davi@point.local", "USER", hash);
        UUID lucas = user("Lucas Martins", "lucas_local", "lucas@point.local", "USER", hash);
        UUID mariana = user("Mariana Alves", "mariana_local", "mariana@point.local", "USER", hash);
        UUID rafael = user("Rafael Costa", "rafael_local", "rafael@point.local", "USER", hash);
        UUID juliana = user("Juliana Prado", "juliana_local", "juliana@point.local", "USER", hash);
        UUID tiago = user("Tiago Ferreira", "tiago_local", "tiago@point.local", "USER", hash);
        UUID camila = user("Camila Nunes", "camila_local", "camila@point.local", "USER", hash);
        UUID bruno = user("Bruno Teixeira", "bruno_local", "bruno@point.local", "USER", hash);

        purgeLegacyDemo();
        // Ana fica 100% limpa (sem check-in, RSVP ou mensagem): remove mensagens de versões antigas do seed.
        jdbc.update("DELETE FROM chat_messages WHERE user_id = ?", ana);

        // Cenário de demonstração: Guarapari - ES (todos no fuso America/Sao_Paulo).
        ZoneId sp = ZoneId.of("America/Sao_Paulo");
        LocalDate nextFriday = nextOrSame(now.atZone(sp).toLocalDate(), DayOfWeek.FRIDAY);

        // 1) Bar da Praia: "com amigos", música ao vivo, agitado. Aberto 24h no seed (a noite vira às 06:00) para a
        //    demonstração estar viva a qualquer hora; a exceção da próxima sexta mantém o dia todo e dá o banner.
        Place bar = establishment(owner, "Bar da Praia", "bar-da-praia", "BAR", 2, "ACTIVE", "America/Sao_Paulo",
                "Guarapari", "ES", "Praia do Morro", "Av. Lib. Rodrigues, 500 - Praia do Morro", "-20.670500",
                "-40.489800", "[\"agitado\",\"musica_ao_vivo\"]", "bardapraia",
                "https://example.com/cardapio/bar-da-praia");
        if (bar.created()) {
            for (int dow = 0; dow < 7; dow++) {
                regular(bar.id(), dow, "06:00", "06:00");
            }
            override(bar.id(), nextFriday, "06:00", "06:00", "Especial DJ Areia");
        }
        conversation(bar.id(), now, List.of(
                new Msg(lucas, "Cheguei agora, o deck já tá bem cheio", 38),
                new Msg(carla, "Tem mesa perto do palco? Somos em 4", 34),
                new Msg(carla, "Achamos uma, valeu!", 31),
                new Msg(rafael, "Fila do caixa tá andando rápido", 24),
                new Msg(beto, "Banda ao vivo começou, som tá ótimo", 19),
                new Msg(mariana, "A dobradinha de caipirinha vale muito a pena", 13),
                new Msg(lucas, "Alguém sabe até que horas tem música?", 8),
                new Msg(davi, "Até umas 2h, depois entra o DJ", 4)));
        checkins(bar.id(), now,
                new Seeded(owner, false, 50, List.of("animado", "musica_ao_vivo"), "Banda ao vivo começou, casa enchendo!"),
                new Seeded(beto, true, 35, List.of("lotado"), null),
                new Seeded(lucas, false, 30, List.of("animado", "musica_ao_vivo"), "Banda começou agora e o som tá ótimo"),
                new Seeded(mariana, true, 28, List.of("lotado"), null),
                new Seeded(rafael, false, 22, List.of("animado", "fila"), "Fila no caixa, mas anda rápido"),
                new Seeded(carla, false, 15, List.of("animado", "promocao"), "Dobradinha de caipirinha rolando"),
                new Seeded(juliana, false, 12, List.of("musica_alta", "promocao"), "Dobradinha rolando, vale a pena"),
                new Seeded(tiago, true, 8, List.of("lotado", "animado"), null),
                new Seeded(davi, false, 5, List.of("animado", "musica_alta"), "Pé na areia e som no talo"));

        // 2) Bistrô da Orla: "a dois", intimista e tranquilo. Aberto 24h no seed; poucos check-ins = "Tranquilo agora".
        Place bistro = establishment(owner, "Bistrô da Orla", "bistro-da-orla", "RESTAURANT", 3, "ACTIVE",
                "America/Sao_Paulo", "Guarapari", "ES", "Enseada Azul", "Rua das Palmeiras, 80 - Enseada Azul",
                "-20.652000", "-40.478000", "[\"intimista\",\"tranquilo\"]", "bistrodaorla",
                "https://example.com/cardapio/bistro-da-orla");
        if (bistro.created()) {
            for (int dow = 0; dow < 7; dow++) {
                regular(bistro.id(), dow, "06:00", "06:00");
            }
        }
        conversation(bistro.id(), now, List.of(
                new Msg(carla, "Mesa de frente pro mar livre, ambiente bem calmo", 39),
                new Msg(beto, "Vinho da casa ótimo, dá pra conversar numa boa", 32),
                new Msg(camila, "Vocês têm opção sem glúten no menu?", 25),
                new Msg(carla, "Tem sim, o risoto de camarão é ótimo", 17),
                new Msg(beto, "Música baixinha, perfeito pra jantar", 6)));
        checkins(bistro.id(), now,
                new Seeded(carla, false, 40, List.of("intimista", "tranquilo"), "Mesa na varanda bem tranquila pra jantar"),
                new Seeded(beto, true, 18, List.of("tranquilo"), null));

        // 3) Praça & Cultura da Orla: "em família", passeios e cultura. Só de dia (09-18): à noite aparece fechada,
        //    o que permite testar o estado "fechado" na vitrine.
        Place praca = establishment(owner, "Praça & Cultura da Orla", "praca-cultura-da-orla", "LIVE_MUSIC", 1,
                "ACTIVE", "America/Sao_Paulo", "Guarapari", "ES", "Centro", "Praça Philomeno Ribeiro, s/n - Centro",
                "-20.673400", "-40.498000", "[\"familiar\",\"tranquilo\"]", "pracaculturaorla", null);
        if (praca.created()) {
            for (int dow = 0; dow < 7; dow++) {
                regular(praca.id(), dow, "09:00", "18:00");
            }
        }

        // 5) Bacutia Beach Club: pôr do sol, DJ e drinks. Aberto 24h no seed; movimento moderado.
        Place bacutia = establishment(owner, "Bacutia Beach Club", "bacutia-beach-club", "BEACH_CLUB", 3, "ACTIVE",
                "America/Sao_Paulo", "Guarapari", "ES", "Praia de Bacutia", "Av. Beira Mar, 1200 - Praia de Bacutia",
                "-20.699000", "-40.497000", "[\"eletronica_dj\",\"agitado\"]", "bacutiabeach",
                "https://example.com/cardapio/bacutia-beach-club");
        if (bacutia.created()) {
            for (int dow = 0; dow < 7; dow++) {
                regular(bacutia.id(), dow, "06:00", "06:00");
            }
        }
        conversation(bacutia.id(), now, List.of(
                new Msg(lucas, "Pôr do sol aqui tá lindo demais", 36),
                new Msg(juliana, "DJ já tá no palco, set de house", 30),
                new Msg(camila, "Tem espaço nas espreguiçadeiras?", 22),
                new Msg(lucas, "Tem sim, perto da piscina", 19),
                new Msg(davi, "Drink de gengibre com limão é o melhor", 11),
                new Msg(mariana, "Já tá enchendo, chega logo", 5)));
        checkins(bacutia.id(), now,
                new Seeded(lucas, false, 34, List.of("dj", "animado"), "Pôr do sol com DJ, combinação perfeita"),
                new Seeded(juliana, false, 28, List.of("dj", "musica_alta"), "Set de house começou"),
                new Seeded(camila, false, 20, List.of("animado"), "Pé na areia e drink na mão"),
                new Seeded(mariana, true, 14, List.of("animado", "lotado"), null),
                new Seeded(davi, false, 9, List.of("dj", "animado"), "Pista na areia bombando"));

        // 6) Castanheiras Pub: chopp artesanal e rock acústico. Aberto 24h no seed; movimento moderado.
        Place castanheiras = establishment(owner, "Castanheiras Pub", "castanheiras-pub", "PUB", 2, "ACTIVE",
                "America/Sao_Paulo", "Guarapari", "ES", "Praia das Castanheiras",
                "Rua das Castanheiras, 45 - Praia das Castanheiras", "-20.664000", "-40.492000",
                "[\"musica_ao_vivo\",\"intimista\"]", "castanheiraspub",
                "https://example.com/cardapio/castanheiras-pub");
        if (castanheiras.created()) {
            for (int dow = 0; dow < 7; dow++) {
                regular(castanheiras.id(), dow, "06:00", "06:00");
            }
        }
        conversation(castanheiras.id(), now, List.of(
                new Msg(tiago, "Chopp artesanal novo na torneira, IPA gelada", 33),
                new Msg(beto, "Rock acústico começa já já", 26),
                new Msg(carla, "Lugar tá aconchegante, dá pra conversar", 18),
                new Msg(bruno, "Sem fila no balcão agora", 10),
                new Msg(tiago, "Pede o hambúrguer da casa, vale muito", 4)));
        checkins(castanheiras.id(), now,
                new Seeded(tiago, false, 32, List.of("musica_ao_vivo", "animado"), "Chopp gelado e rock acústico"),
                new Seeded(beto, false, 24, List.of("intimista", "musica_ao_vivo"), "Chopp gelado e sem fila no balcão"),
                new Seeded(carla, false, 16, List.of("intimista"), "Ambiente aconchegante com banda no canto"),
                new Seeded(bruno, true, 7, List.of("animado"), null));

        // 7) Mirante Lounge: rooftop com coquetelaria. Aberto 24h no seed; tranquilo (1 check-in).
        Place mirante = establishment(owner, "Mirante Lounge", "mirante-lounge", "LOUNGE", 3, "ACTIVE",
                "America/Sao_Paulo", "Guarapari", "ES", "Peracanga", "Rua do Mirante, 300 - Peracanga",
                "-20.640000", "-40.470000", "[\"intimista\",\"tranquilo\"]", "mirantelounge",
                "https://example.com/cardapio/mirante-lounge");
        if (mirante.created()) {
            for (int dow = 0; dow < 7; dow++) {
                regular(mirante.id(), dow, "06:00", "06:00");
            }
        }
        checkins(mirante.id(), now,
                new Seeded(rafael, false, 20, List.of("tranquilo", "intimista"), "Rooftop vazio, vista incrível e drink autoral"));

        // 8) Assinatura vencida: some da vitrine, da agenda da cidade e o GET/chat respondem 403 SUBSCRIPTION_INACTIVE.
        Place overdue = establishment(owner, "Quiosque Atlântico", "quiosque-atlantico", "BAR", 1, "PAST_DUE",
                "America/Sao_Paulo", "Guarapari", "ES", "Meaípe", "Rodovia do Sol, km 10 - Meaípe", "-20.738000",
                "-40.508000", "[]", null, null);
        if (overdue.created()) {
            for (int dow = 0; dow < 7; dow++) {
                regular(overdue.id(), dow, "10:00", "22:00");
            }
        }

        // 9) Agenda: 12 eventos/promos sempre vigentes (reexecutar o seed reagenda os que já terminaram) cobrindo as
        //    abas Hoje, Amanhã e Fim de semana. Ana fica sem RSVP para o teste manual.
        UUID musica = event(bar.id(), "Música ao vivo", "LINEUP", sp, now, null, 0, "19:00", 7,
                "Banda ao vivo no deck: MPB, forró e pop rock com os pés na areia.");
        UUID caipirinha = event(bar.id(), "Dobradinha de caipirinha", "PROMO", sp, now, null, 0, "17:00", 4,
                "Pediu uma, leva duas: todas as caipirinhas em dobro até as 21h.");
        UUID areia = event(bar.id(), "Especial DJ Areia", "EVENT", sp, now, DayOfWeek.FRIDAY, 0, "22:00", 7,
                "Noite estendida com DJ Areia e pista na beira do mar.");
        UUID jantar = event(bistro.id(), "Jantar acústico", "EVENT", sp, now, null, 1, "20:00", 3,
                "Voz e violão ao vivo com menu de frutos do mar para casais.");
        UUID vinhos = event(bistro.id(), "Noite de vinhos", "EVENT", sp, now, DayOfWeek.SATURDAY, 0, "19:30", 4,
                "Degustação harmonizada com sommelier e petiscos da casa.");
        UUID feira = event(praca.id(), "Feira cultural", "EVENT", sp, now, DayOfWeek.SATURDAY, 0, "10:00", 7,
                "Artesanato capixaba, comidas típicas e oficinas para a família toda.");
        UUID jazz = event(praca.id(), "Tarde de Jazz", "LINEUP", sp, now, DayOfWeek.SUNDAY, 0, "15:00", 3,
                "Trio de jazz ao ar livre na praça, com entrada gratuita.");
        UUID sunset = event(bacutia.id(), "Sunset com DJ", "LINEUP", sp, now, null, 0, "16:00", 5,
                "Pôr do sol com DJ residente, house e drinks autorais na areia.");
        UUID pool = event(bacutia.id(), "Pool party de sábado", "EVENT", sp, now, DayOfWeek.SATURDAY, 0, "14:00", 8,
                "Piscina, DJ convidado e combos de drinks para o grupo todo.");
        UUID chopp = event(castanheiras.id(), "Double chopp", "PROMO", sp, now, null, 0, "18:00", 5,
                "Chopp artesanal em dobro até as 23h, todos os dias.");
        UUID rock = event(castanheiras.id(), "Rock acústico", "LINEUP", sp, now, null, 1, "21:00", 3,
                "Clássicos do rock em versão acústica, ao vivo no pub.");
        UUID coquetelaria = event(mirante.id(), "Noite de coquetelaria", "EVENT", sp, now, DayOfWeek.SATURDAY, 0, "20:00", 6,
                "Drinks autorais com bartender convidado e vista panorâmica.");
        rsvp(musica, owner, "CONFIRMED", beto, "CONFIRMED", carla, "INTERESTED", davi, "INTERESTED",
                lucas, "CONFIRMED", mariana, "CONFIRMED", rafael, "INTERESTED");
        rsvp(caipirinha, carla, "INTERESTED", juliana, "INTERESTED");
        rsvp(areia, beto, "CONFIRMED", carla, "CONFIRMED", owner, "INTERESTED", tiago, "CONFIRMED", bruno, "INTERESTED");
        rsvp(jantar, carla, "CONFIRMED", owner, "INTERESTED", camila, "INTERESTED");
        rsvp(vinhos, camila, "CONFIRMED", beto, "INTERESTED");
        rsvp(feira, davi, "CONFIRMED", beto, "INTERESTED", carla, "INTERESTED", juliana, "CONFIRMED",
                camila, "INTERESTED");
        rsvp(jazz, carla, "CONFIRMED", owner, "INTERESTED", mariana, "INTERESTED");
        rsvp(sunset, lucas, "CONFIRMED", juliana, "CONFIRMED", camila, "CONFIRMED", mariana, "INTERESTED");
        rsvp(pool, lucas, "CONFIRMED", rafael, "CONFIRMED", tiago, "INTERESTED", bruno, "INTERESTED");
        rsvp(chopp, tiago, "CONFIRMED", beto, "CONFIRMED", bruno, "CONFIRMED", rafael, "INTERESTED");
        rsvp(rock, tiago, "CONFIRMED", davi, "INTERESTED", lucas, "INTERESTED");
        rsvp(coquetelaria, mariana, "CONFIRMED", juliana, "CONFIRMED", rafael, "INTERESTED");

        log.info("Seed local pronto. Login de teste: ana@point.local / {} (dono: dono@point.local)", PASSWORD);
    }

    /**
     * Remove os estabelecimentos de exemplo antigos (cenário Recife/São Paulo) que o seed anterior criou, para o
     * banco local ficar 100% Guarapari. Só mexe nesses slugs; apaga as mensagens de chat antes (FK RESTRICT).
     */
    private void purgeLegacyDemo() {
        String[] legacy = {"bar-do-ze", "pista-24h", "lounge-intimista", "boteco-inadimplente"};
        for (String slug : legacy) {
            jdbc.update("DELETE FROM chat_messages WHERE establishment_id IN (SELECT id FROM establishments WHERE slug = ?)", slug);
            jdbc.update("DELETE FROM establishments WHERE slug = ?", slug);
        }
    }

    private UUID user(String name, String username, String email, String role, String hash) {
        List<UUID> existing = jdbc.queryForList("SELECT id FROM users WHERE lower(email) = ?", UUID.class, email);
        if (!existing.isEmpty()) {
            return existing.getFirst();
        }
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, name, username, email, password_hash, role) VALUES (?, ?, ?, ?, ?, ?)",
                id, name, username, email, hash, role);
        return id;
    }

    private record Place(UUID id, boolean created) {
    }

    /**
     * Cria o estabelecimento ou, se o slug já existe (seed anterior), só completa bairro e cardápio.
     * Horários e mensagens são semeados apenas quando {@code created}.
     */
    private Place establishment(UUID owner, String name, String slug, String category, int tier, String subscription,
                                String timezone, String city, String state, String neighborhood, String address,
                                String lat, String lng, String ambience, String instagram, String menuUrl) {
        List<UUID> existing = jdbc.queryForList("SELECT id FROM establishments WHERE slug = ?", UUID.class, slug);
        if (!existing.isEmpty()) {
            jdbc.update("""
                    UPDATE establishments SET neighborhood = COALESCE(neighborhood, ?), menu_url = COALESCE(menu_url, ?)
                    WHERE id = ?""", neighborhood, menuUrl, existing.getFirst());
            return new Place(existing.getFirst(), false);
        }
        UUID id = UUID.randomUUID();
        jdbc.update("""
                        INSERT INTO establishments (id, owner_id, name, slug, category, price_tier, ambience_tags,
                            address, neighborhood, city, state, latitude, longitude, timezone, instagram_handle,
                            menu_url, subscription_status)
                        VALUES (?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?::numeric, ?::numeric, ?, ?, ?, ?)""",
                id, owner, name, slug, category, tier, ambience, address, neighborhood, city, state, lat, lng, timezone,
                instagram, menuUrl, subscription);
        return new Place(id, true);
    }

    private void regular(UUID establishment, int dayOfWeek, String open, String close) {
        LocalTime o = LocalTime.parse(open);
        LocalTime c = LocalTime.parse(close);
        jdbc.update("""
                INSERT INTO establishment_regular_hours (establishment_id, day_of_week, open_time, close_time, closes_next_day)
                VALUES (?, ?, ?, ?, ?)""", establishment, dayOfWeek, o, c, !c.isAfter(o));
    }

    private void closedDay(UUID establishment, int dayOfWeek) {
        jdbc.update("""
                INSERT INTO establishment_regular_hours (establishment_id, day_of_week, is_closed)
                VALUES (?, ?, TRUE)""", establishment, dayOfWeek);
    }

    private void override(UUID establishment, LocalDate date, String open, String close, String reason) {
        LocalTime o = LocalTime.parse(open);
        LocalTime c = LocalTime.parse(close);
        jdbc.update("""
                INSERT INTO establishment_hour_overrides (establishment_id, override_date, open_time, close_time,
                    closes_next_day, reason)
                VALUES (?, ?, ?, ?, ?, ?)""", establishment, date, o, c, !c.isAfter(o), reason);
    }

    private void closedOverride(UUID establishment, LocalDate date, String reason) {
        jdbc.update("""
                INSERT INTO establishment_hour_overrides (establishment_id, override_date, is_closed, reason)
                VALUES (?, ?, TRUE, ?)""", establishment, date, reason);
    }

    private record Msg(UUID author, String content, int minutesAgo) {
    }

    /**
     * Conversa na noite operacional vigente do local (a mesma que a API lê por padrão). Idempotente: se a noite
     * já tem ao menos essas mensagens, não faz nada; senão substitui as mensagens de seed da noite pela conversa
     * completa (mais antigas primeiro: o id, usado como cursor, cresce com o tempo).
     */
    private void conversation(UUID establishmentId, Instant now, List<Msg> msgs) {
        Establishment establishment = establishmentRepository.findById(establishmentId).orElseThrow();
        LocalDate night = operatingHoursService.statusAt(establishment, now).operationalDate();
        Integer current = jdbc.queryForObject(
                "SELECT count(*) FROM chat_messages WHERE establishment_id = ? AND operational_date = ?",
                Integer.class, establishmentId, night);
        if (current != null && current >= msgs.size()) {
            return;
        }
        jdbc.update("DELETE FROM chat_messages WHERE establishment_id = ? AND operational_date = ?",
                establishmentId, night);
        for (Msg m : msgs) {
            jdbc.update("""
                    INSERT INTO chat_messages (establishment_id, user_id, operational_date, content, created_at)
                    VALUES (?, ?, ?, ?, ?)""", establishmentId, m.author(), night, m.content(),
                    OffsetDateTime.ofInstant(now.minusSeconds(m.minutesAgo() * 60L), ZoneOffset.UTC));
        }
    }

    /**
     * Cria o evento (ou o reagenda, se o de mesmo título já terminou) e devolve o id. Começa no próximo horário
     * {@code time} do fuso do local que ainda não terminou: diário, ou semanal quando {@code weekday != null};
     * {@code minDaysAhead} = 1 faz a ocorrência cair (no mínimo) amanhã.
     */
    private UUID event(UUID establishmentId, String title, String type, ZoneId zone, Instant now, DayOfWeek weekday,
                       int minDaysAhead, String time, int durationHours, String description) {
        LocalDate date = now.atZone(zone).toLocalDate().plusDays(minDaysAhead);
        if (weekday != null) {
            date = nextOrSame(date, weekday);
        }
        Instant start = date.atTime(LocalTime.parse(time)).atZone(zone).toInstant();
        Instant end = start.plusSeconds(durationHours * 3600L);
        int stepDays = weekday != null ? 7 : 1;
        while (!end.isAfter(now)) {
            start = start.atZone(zone).plusDays(stepDays).toInstant();
            end = start.plusSeconds(durationHours * 3600L);
        }
        List<UUID> existing = jdbc.queryForList(
                "SELECT id FROM events_and_promos WHERE establishment_id = ? AND title = ?", UUID.class,
                establishmentId, title);
        if (!existing.isEmpty()) {
            jdbc.update("UPDATE events_and_promos SET starts_at = ?, ends_at = ? WHERE id = ? AND COALESCE(ends_at, starts_at) < ?",
                    odt(start), odt(end), existing.getFirst(), odt(now));
            return existing.getFirst();
        }
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO events_and_promos (id, establishment_id, title, description, type, starts_at, ends_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)""", id, establishmentId, title, description, type, odt(start), odt(end));
        return id;
    }

    /** Pares (usuário, status). Idempotente: não sobrescreve um RSVP que a pessoa já tenha mudado. */
    private void rsvp(UUID eventId, Object... userAndStatus) {
        for (int i = 0; i < userAndStatus.length; i += 2) {
            jdbc.update("""
                    INSERT INTO event_rsvps (event_id, user_id, status) VALUES (?, ?, ?)
                    ON CONFLICT (event_id, user_id) DO NOTHING""", eventId, userAndStatus[i], userAndStatus[i + 1]);
        }
    }

    private static OffsetDateTime odt(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private record Seeded(UUID user, boolean anonymous, int minutesAgo, List<String> vibes, String caption) {
    }

    /**
     * Check-ins de exemplo na noite vigente. Idempotente: se a pessoa já tem check-in na noite (seed antigo,
     * sem vibe), só completa as tags/legenda.
     */
    private void checkins(UUID establishmentId, Instant now, Seeded... seeded) {
        Establishment establishment = establishmentRepository.findById(establishmentId).orElseThrow();
        LocalDate night = operatingHoursService.statusAt(establishment, now).operationalDate();
        for (Seeded c : seeded) {
            jdbc.update("""
                    INSERT INTO checkins (user_id, establishment_id, operational_date, is_anonymous, vibe_tags, caption, created_at)
                    VALUES (?, ?, ?, ?, ?::jsonb, ?, ?)
                    ON CONFLICT (user_id, establishment_id, operational_date) DO UPDATE
                        SET vibe_tags = EXCLUDED.vibe_tags, caption = EXCLUDED.caption
                        WHERE checkins.vibe_tags = '[]'::jsonb""",
                    c.user(), establishmentId, night, c.anonymous(), toJson(c.vibes()), c.caption(),
                    OffsetDateTime.ofInstant(now.minusSeconds(60L * c.minutesAgo()), ZoneOffset.UTC));
        }
    }

    private static String toJson(List<String> tags) {
        return tags.stream().map(t -> "\"" + t + "\"").collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private static LocalDate nextOrSame(LocalDate from, DayOfWeek day) {
        LocalDate d = from;
        while (d.getDayOfWeek() != day) {
            d = d.plusDays(1);
        }
        return d;
    }
}
