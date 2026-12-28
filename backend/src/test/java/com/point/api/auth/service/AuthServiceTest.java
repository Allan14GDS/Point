package com.point.api.auth.service;

import com.point.api.auth.web.dto.AuthResponse;
import com.point.api.auth.web.dto.LoginRequest;
import com.point.api.auth.web.dto.RegisterRequest;
import com.point.api.common.error.ApiException;
import com.point.api.user.domain.User;
import com.point.api.user.domain.UserRole;
import com.point.api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T20:00:00Z");
    private static final String SENHA = "senha-forte-123";
    private static final String HASH = "{bcrypt}hash-da-senha";
    private static final IssuedToken TOKEN = new IssuedToken("jwt-emitido", NOW.plusSeconds(3600));

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private TokenService tokenService;
    @Mock
    private Clock clock;

    @InjectMocks
    private AuthService authService;

    private static User usuarioExistente(String email) {
        return User.register("Ana", "ana", email, HASH, NOW);
    }

    @Test
    void deveCadastrarUsuarioComSenhaCriptografadaRoleUserEEmitirTokenQuandoDadosForemValidos() {
        // Arrange
        when(clock.instant()).thenReturn(NOW);
        when(passwordEncoder.encode(SENHA)).thenReturn(HASH);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tokenService.issue(any(User.class))).thenReturn(TOKEN);

        // Act
        AuthResponse response = authService.register(
                new RegisterRequest("Ana Souza", "ana.souza", "ana@exemplo.com", SENHA));

        // Assert
        ArgumentCaptor<User> salvo = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(salvo.capture());
        assertEquals(HASH, salvo.getValue().getPasswordHash());
        assertThat(salvo.getValue().getPasswordHash()).doesNotContain(SENHA);
        assertEquals(UserRole.USER, salvo.getValue().getRole());
        assertEquals("jwt-emitido", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals("USER", response.user().role());
    }

    @Test
    void deveLancarExcecaoQuandoEmailJaEstiverCadastrado() {
        // Arrange
        when(userRepository.existsByNormalizedEmail("ana@exemplo.com")).thenReturn(true);
        RegisterRequest request = new RegisterRequest("Ana", "ana", "ana@exemplo.com", SENHA);

        // Act
        ApiException ex = assertThrows(ApiException.class, () -> authService.register(request));

        // Assert
        assertEquals("EMAIL_ALREADY_REGISTERED", ex.getCode());
        assertEquals(409, ex.getStatus().value());
        assertEquals("Este e-mail já está cadastrado.", ex.getMessage());
        verify(userRepository, never()).saveAndFlush(any());
        verify(tokenService, never()).issue(any());
    }

    @Test
    void deveLancarExcecaoQuandoUsernameJaEstiverEmUso() {
        // Arrange
        when(userRepository.existsByUsername("ana")).thenReturn(true);
        RegisterRequest request = new RegisterRequest("Ana", "ANA", "ana@exemplo.com", SENHA);

        // Act
        ApiException ex = assertThrows(ApiException.class, () -> authService.register(request));

        // Assert
        assertEquals("USERNAME_TAKEN", ex.getCode());
        assertEquals("Este nome de usuário já está em uso.", ex.getMessage());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void deveTraduzirParaConflitoQuandoIndiceUnicoDeEmailForViolado() {
        // Arrange
        when(clock.instant()).thenReturn(NOW);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"ux_users_email_lower\""));
        RegisterRequest request = new RegisterRequest("Ana", "ana", "ana@exemplo.com", SENHA);

        // Act
        ApiException ex = assertThrows(ApiException.class, () -> authService.register(request));

        // Assert
        assertEquals(409, ex.getStatus().value());
        assertEquals("EMAIL_ALREADY_REGISTERED", ex.getCode());
        verify(tokenService, never()).issue(any());
    }

    @Test
    void deveTraduzirParaConflitoQuandoIndiceUnicoDeUsernameForVioladoNaCausa() {
        // Arrange
        when(clock.instant()).thenReturn(NOW);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException(
                "could not execute statement", new RuntimeException("violates unique constraint \"ux_users_username\"")));
        RegisterRequest request = new RegisterRequest("Ana", "ana", "ana@exemplo.com", SENHA);

        // Act
        ApiException ex = assertThrows(ApiException.class, () -> authService.register(request));

        // Assert
        assertEquals(409, ex.getStatus().value());
        assertEquals("USERNAME_TAKEN", ex.getCode());
    }

    @Test
    void devePropagarExcecaoOriginalQuandoViolacaoDeIntegridadeNaoForDeUnicidadeConhecida() {
        // Arrange
        when(clock.instant()).thenReturn(NOW);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("outra restrição"));
        RegisterRequest request = new RegisterRequest("Ana", "ana", "ana@exemplo.com", SENHA);

        // Act + Assert
        DataIntegrityViolationException ex = assertThrows(DataIntegrityViolationException.class,
                () -> authService.register(request));
        assertEquals("outra restrição", ex.getMessage());
    }

    @Test
    void deveLancarExcecaoQuandoSenhaExcederSetentaEDoisBytesEmUtf8() {
        // Arrange
        String senhaLonga = "ç".repeat(40); // 40 caracteres = 80 bytes
        RegisterRequest request = new RegisterRequest("Ana", "ana", "ana@exemplo.com", senhaLonga);

        // Act
        ApiException ex = assertThrows(ApiException.class, () -> authService.register(request));

        // Assert
        assertEquals("PASSWORD_TOO_LONG", ex.getCode());
        assertEquals(400, ex.getStatus().value());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void deveLancarExcecaoSemEmitirTokenQuandoSenhaDoLoginForIncorreta() {
        // Arrange
        User ana = usuarioExistente("ana@exemplo.com");
        when(userRepository.findByNormalizedEmail("ana@exemplo.com")).thenReturn(Optional.of(ana));
        when(passwordEncoder.matches("errada", HASH)).thenReturn(false);
        LoginRequest request = new LoginRequest("ana@exemplo.com", "errada");

        // Act
        ApiException ex = assertThrows(ApiException.class, () -> authService.login(request));

        // Assert
        assertEquals("INVALID_CREDENTIALS", ex.getCode());
        assertEquals(401, ex.getStatus().value());
        assertEquals("E-mail ou senha inválidos.", ex.getMessage());
        verify(tokenService, never()).issue(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ana@exemplo.com", "ANA@EXEMPLO.COM", "  Ana@Exemplo.COM", "ana@exemplo.com   ", "\t Ana@Exemplo.com \n"})
    void deveNormalizarEmailParaMinusculasSemEspacosAntesDeValidarDuplicidadeECadastrar(String emailBruto) {
        // Arrange
        when(clock.instant()).thenReturn(NOW);
        when(passwordEncoder.encode(SENHA)).thenReturn(HASH);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tokenService.issue(any(User.class))).thenReturn(TOKEN);

        // Act
        authService.register(new RegisterRequest("Ana", "ana", emailBruto, SENHA));

        // Assert
        verify(userRepository).existsByNormalizedEmail("ana@exemplo.com");
        ArgumentCaptor<User> salvo = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(salvo.capture());
        assertEquals("ana@exemplo.com", salvo.getValue().getEmail());
    }

    @Test
    void deveLancarCredenciaisInvalidasSemEmitirTokenQuandoEmailDoLoginNaoExistir() {
        // Arrange
        when(userRepository.findByNormalizedEmail("ninguem@exemplo.com")).thenReturn(Optional.empty());
        LoginRequest request = new LoginRequest("  Ninguem@Exemplo.com ", "qualquer");

        // Act
        ApiException ex = assertThrows(ApiException.class, () -> authService.login(request));

        // Assert
        assertEquals("INVALID_CREDENTIALS", ex.getCode());
        assertEquals("E-mail ou senha inválidos.", ex.getMessage());
        verify(tokenService, never()).issue(any());
    }

    @Test
    void deveEmitirTokenQuandoCredenciaisDoLoginForemCorretas() {
        // Arrange
        User ana = usuarioExistente("ana@exemplo.com");
        when(userRepository.findByNormalizedEmail("ana@exemplo.com")).thenReturn(Optional.of(ana));
        when(passwordEncoder.matches(SENHA, HASH)).thenReturn(true);
        when(tokenService.issue(ana)).thenReturn(TOKEN);

        // Act
        AuthResponse response = authService.login(new LoginRequest(" ANA@exemplo.com", SENHA));

        // Assert
        assertEquals("jwt-emitido", response.accessToken());
        assertEquals("ana@exemplo.com", response.user().email());
    }
}
