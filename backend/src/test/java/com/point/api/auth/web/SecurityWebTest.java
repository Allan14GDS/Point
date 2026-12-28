package com.point.api.auth.web;

import com.point.api.auth.service.AuthService;
import com.point.api.auth.service.TokenService;
import com.point.api.auth.web.dto.AuthResponse;
import com.point.api.auth.web.dto.UserResponse;
import com.point.api.chat.service.ChatService;
import com.point.api.chat.web.ChatController;
import com.point.api.chat.web.dto.ChatMessageResponse;
import com.point.api.common.config.ClockConfig;
import com.point.api.common.config.SecurityConfig;
import com.point.api.common.security.JwtConfig;
import com.point.api.common.security.JwtProperties;
import com.point.api.user.domain.User;
import com.point.api.user.domain.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Camada web + segurança reais (filtros, JWT, validação); serviços mockados. */
@WebMvcTest(controllers = {AuthController.class, ChatController.class})
@Import({SecurityConfig.class, JwtConfig.class, ClockConfig.class, TokenService.class})
@EnableConfigurationProperties(JwtProperties.class)
@TestPropertySource(properties = {
        "point.security.jwt.secret=test-secret-with-at-least-32-bytes-long!!",
        "point.security.jwt.issuer=point-api",
        "point.security.jwt.ttl=1h",
        "point.cors.allowed-origins=http://localhost:5173"
})
class SecurityWebTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID PLACE_ID = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokenService;
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private ChatService chatService;

    private String tokenFor(UUID userId) {
        User user = mock(User.class);
        when(user.getId()).thenReturn(userId);
        when(user.getUsername()).thenReturn("ana");
        when(user.getRole()).thenReturn(UserRole.USER);
        return tokenService.issue(user).value();
    }

    @Test
    void loginEhPublico() throws Exception {
        UserResponse ana = new UserResponse(USER_ID, "Ana", "ana", "ana@exemplo.com", "USER", null, Instant.now());
        when(authService.login(any())).thenReturn(AuthResponse.bearer("tok", Instant.now(), ana));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@exemplo.com\",\"password\":\"senha-forte-123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("tok"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void cadastroInvalidoRetorna400() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ana\",\"username\":\"a\",\"email\":\"nao-e-email\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(authService);
    }

    @Test
    void meExigeToken() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void meComTokenValidoUsaOSubject() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenFor(USER_ID)))
                .andExpect(status().isOk());
        verify(authService).me(USER_ID);
    }

    @Test
    void enviarMensagemNoChatExigeToken() throws Exception {
        mvc.perform(post("/api/establishments/{id}/chat/messages", PLACE_ID)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"tá cheio?\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(chatService);
    }

    @Test
    void tokenInvalidoRetorna401() throws Exception {
        mvc.perform(post("/api/establishments/{id}/chat/messages", PLACE_ID)
                        .header("Authorization", "Bearer abc.def.ghi")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"tá cheio?\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enviarMensagemComTokenChegaAoServicoComOUsuarioDoToken() throws Exception {
        when(chatService.sendMessage(eq(PLACE_ID), eq(USER_ID), any()))
                .thenReturn(new ChatMessageResponse(1L, null, "tá cheio?", Instant.now()));

        mvc.perform(post("/api/establishments/{id}/chat/messages", PLACE_ID)
                        .header("Authorization", "Bearer " + tokenFor(USER_ID))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"tá cheio?\"}"))
                .andExpect(status().isCreated());
        verify(chatService).sendMessage(PLACE_ID, USER_ID, "tá cheio?");
    }

    @Test
    void leituraDoChatEhPublica() throws Exception {
        mvc.perform(get("/api/establishments/{id}/chat/status", PLACE_ID)).andExpect(status().isOk());
    }

    @Test
    void cadastroValidaSenhaEmBytesUtf8() throws Exception {
        // 40 caracteres = 80 bytes em UTF-8: passa em @Size(max = 72) por caracteres, mas excede o limite do BCrypt.
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ana\",\"username\":\"ana\",\"email\":\"ana@exemplo.com\",\"password\":\""
                                + "ç".repeat(40) + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(authService);
    }
}
