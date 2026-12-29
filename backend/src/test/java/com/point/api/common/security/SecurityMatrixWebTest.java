package com.point.api.common.security;

import com.point.api.auth.service.AuthService;
import com.point.api.auth.service.TokenService;
import com.point.api.auth.web.AuthController;
import com.point.api.chat.service.ChatService;
import com.point.api.chat.web.ChatController;
import com.point.api.checkin.service.CheckinService;
import com.point.api.checkin.web.CheckinController;
import com.point.api.common.config.ClockConfig;
import com.point.api.common.config.SecurityConfig;
import com.point.api.establishment.service.EstablishmentQueryService;
import com.point.api.establishment.web.EstablishmentController;
import com.point.api.event.service.CityAgendaService;
import com.point.api.event.service.EventService;
import com.point.api.event.web.CityAgendaController;
import com.point.api.event.web.EventController;
import com.point.api.owner.service.OwnerEstablishmentService;
import com.point.api.owner.service.OwnerEventService;
import com.point.api.owner.service.OwnerHoursService;
import com.point.api.owner.web.OwnerController;
import com.point.api.establishment.web.dto.TonightOverrideResponse;
import com.point.api.user.domain.User;
import com.point.api.user.domain.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Matriz 401/403 de todas as rotas, com filtros e JWT reais e serviços mockados. */
@WebMvcTest(controllers = {AuthController.class, ChatController.class, CheckinController.class,
        EventController.class, CityAgendaController.class, EstablishmentController.class, OwnerController.class})
@Import({SecurityConfig.class, JwtConfig.class, ClockConfig.class, TokenService.class})
@EnableConfigurationProperties(JwtProperties.class)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.security.jwt.issuer=point-api",
        "point.security.jwt.ttl=1h",
        "point.cors.allowed-origins=http://localhost:5173"
})
class SecurityMatrixWebTest {

    private static final String ID = UUID.randomUUID().toString();
    private static final String PLACE = "/api/establishments/" + ID;
    private static final String OWNER = "/api/owner/establishments";
    private static final String MINE = OWNER + "/" + ID;
    private static final String ORIGIN = "http://localhost:5173";

    record Route(HttpMethod method, String path, String body) {
        @Override
        public String toString() {
            return method + " " + path.replace(ID, "{id}");
        }
    }

    private static Route route(HttpMethod method, String path) {
        return new Route(method, path, null);
    }

    static Stream<Route> authenticatedRoutes() {
        return Stream.of(
                route(HttpMethod.GET, "/api/auth/me"),
                new Route(HttpMethod.POST, PLACE + "/chat/messages", "{\"content\":\"oi\"}"),
                new Route(HttpMethod.POST, PLACE + "/checkins", "{}"),
                new Route(HttpMethod.PUT, PLACE + "/events/" + ID + "/rsvp", "{\"status\":\"CONFIRMED\"}"),
                route(HttpMethod.DELETE, PLACE + "/events/" + ID + "/rsvp"));
    }

    static Stream<Route> ownerRoutes() {
        return Stream.of(
                route(HttpMethod.GET, OWNER),
                route(HttpMethod.GET, MINE),
                new Route(HttpMethod.PATCH, MINE, "{}"),
                new Route(HttpMethod.PUT, MINE + "/hours", "{\"days\":[]}"),
                route(HttpMethod.GET, MINE + "/overrides"),
                new Route(HttpMethod.POST, MINE + "/overrides", "{\"date\":\"2026-12-20\",\"closed\":true}"),
                route(HttpMethod.DELETE, MINE + "/overrides/2026-12-20"),
                route(HttpMethod.GET, MINE + "/events"),
                new Route(HttpMethod.POST, MINE + "/events",
                        "{\"title\":\"X\",\"type\":\"EVENT\",\"startsAt\":\"2026-12-20T20:00:00\"}"),
                route(HttpMethod.DELETE, MINE + "/events/" + ID));
    }

    static Stream<Route> publicRoutes() {
        return Stream.of("", "/" + ID, "/" + ID + "/chat/status", "/" + ID + "/chat/messages", "/" + ID + "/checkins",
                        "/" + ID + "/checkins/summary", "/" + ID + "/events")
                .map(suffix -> route(HttpMethod.GET, "/api/establishments" + suffix))
                .collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toList(), routes -> {
                    routes.add(route(HttpMethod.GET, "/api/events"));
                    return routes.stream();
                }));
    }

    static Stream<Route> protectedRoutes() {
        return Stream.concat(authenticatedRoutes(), ownerRoutes());
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private JwtEncoder encoder;
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private ChatService chatService;
    @MockitoBean
    private CheckinService checkinService;
    @MockitoBean
    private EventService eventService;
    @MockitoBean
    private CityAgendaService cityAgendaService;
    @MockitoBean
    private EstablishmentQueryService queryService;
    @MockitoBean
    private OwnerEstablishmentService ownerEstablishments;
    @MockitoBean
    private OwnerHoursService ownerHours;
    @MockitoBean
    private OwnerEventService ownerEvents;

    @BeforeEach
    void setUp() {
        when(ownerHours.upsertOverride(any(), any(), any())).thenReturn(new OwnerHoursService.UpsertResult(
                new TonightOverrideResponse(LocalDate.of(2026, 12, 20), true, null, null, false, null), false));
    }

    private String token(UserRole role) {
        User user = mock(User.class);
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(user.getUsername()).thenReturn("ana");
        when(user.getRole()).thenReturn(role);
        return tokenService.issue(user).value();
    }

    private String custom(String issuer, String subject, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject(subject)
                .issuedAt(expiresAt.minus(1, ChronoUnit.HOURS)).expiresAt(expiresAt)
                .claim("roles", List.of("ESTABLISHMENT_OWNER")).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static MockHttpServletRequestBuilder call(Route route, String token) {
        MockHttpServletRequestBuilder request = request(route.method(), route.path());
        if (route.body() != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(route.body());
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return request;
    }

    private int statusOf(Route route, String token) throws Exception {
        return mvc.perform(call(route, token)).andReturn().getResponse().getStatus();
    }

    @ParameterizedTest
    @MethodSource("protectedRoutes")
    void rotaProtegidaSemTokenResponde401(Route route) throws Exception {
        assertThat(statusOf(route, null)).isEqualTo(401);
    }

    @ParameterizedTest
    @MethodSource("protectedRoutes")
    void tokenExpiradoResponde401(Route route) throws Exception {
        String expired = custom("point-api", UUID.randomUUID().toString(), Instant.now().minus(5, ChronoUnit.MINUTES));

        assertThat(statusOf(route, expired)).isEqualTo(401);
    }

    @ParameterizedTest
    @MethodSource("ownerRoutes")
    void painelRecusaUsuarioComum(Route route) throws Exception {
        mvc.perform(call(route, token(UserRole.USER)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @ParameterizedTest
    @MethodSource("ownerRoutes")
    void painelAceitaDonoEAdmin(Route route) throws Exception {
        for (UserRole role : List.of(UserRole.ESTABLISHMENT_OWNER, UserRole.ADMIN)) {
            assertThat(statusOf(route, token(role))).isBetween(200, 204);
        }
    }

    @ParameterizedTest
    @MethodSource("publicRoutes")
    void leituraPublicaNaoExigeToken(Route route) throws Exception {
        assertThat(statusOf(route, null)).isEqualTo(200);
    }

    /**
     * Decisão explícita: token apresentado e inválido é 401 também em rota pública (nunca vira "visitante" em
     * silêncio). O frontend descarta a sessão vencida e, sem token, refaz a leitura.
     */
    @ParameterizedTest
    @MethodSource("publicRoutes")
    void tokenExpiradoEmRotaPublicaResponde401(Route route) throws Exception {
        String expired = custom("point-api", UUID.randomUUID().toString(), Instant.now().minus(5, ChronoUnit.MINUTES));

        assertThat(statusOf(route, expired)).isEqualTo(401);
    }

    @Test
    void emissorErradoResponde401() throws Exception {
        String other = custom("outro", UUID.randomUUID().toString(), Instant.now().plus(1, ChronoUnit.HOURS));

        assertThat(statusOf(route(HttpMethod.GET, "/api/auth/me"), other)).isEqualTo(401);
    }

    @Test
    void subjectQueNaoEhUuidResponde401ComCodigo() throws Exception {
        String bad = custom("point-api", "nao-e-uuid", Instant.now().plus(1, ChronoUnit.HOURS));

        for (Route route : List.of(route(HttpMethod.GET, "/api/auth/me"), route(HttpMethod.GET, OWNER),
                route(HttpMethod.GET, "/api/events"), new Route(HttpMethod.POST, PLACE + "/checkins", "{}"))) {
            mvc.perform(call(route, bad))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_TOKEN_SUBJECT"));
        }
    }

    @Test
    void preflightDaOrigemPermitidaPassaSemToken() throws Exception {
        for (String method : List.of("GET", "POST", "PUT", "PATCH", "DELETE")) {
            mvc.perform(options(MINE).header("Origin", ORIGIN)
                            .header("Access-Control-Request-Method", method)
                            .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ORIGIN));
        }
    }

    @Test
    void origemDesconhecidaEhRecusada() throws Exception {
        mvc.perform(options(MINE).header("Origin", "https://malicioso.example")
                        .header("Access-Control-Request-Method", "PATCH"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void resposta401LevaCabecalhoCorsParaOFrontendConseguirLer() throws Exception {
        mvc.perform(call(route(HttpMethod.GET, OWNER), null).header("Origin", ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", ORIGIN));
    }
}
