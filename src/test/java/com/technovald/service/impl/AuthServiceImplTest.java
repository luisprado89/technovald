package com.technovald.service.impl;

import com.technovald.dto.request.ActivateAccountRequest;
import com.technovald.dto.request.ChangePasswordRequest;
import com.technovald.dto.request.ForgotPasswordRequest;
import com.technovald.dto.request.LoginRequest;
import com.technovald.dto.request.ResetPasswordRequest;
import com.technovald.dto.response.AuthResponse;
import com.technovald.entity.Persona;
import com.technovald.entity.Usuario;
import com.technovald.enums.PropositoCodigo;
import com.technovald.enums.RolUsuario;
import com.technovald.exception.AccountLockedException;
import com.technovald.exception.BusinessRuleException;
import com.technovald.exception.InvalidCodeException;
import com.technovald.exception.ResourceNotFoundException;
import com.technovald.repository.mysql.UsuarioRepository;
import com.technovald.security.CustomUserDetailsService;
import com.technovald.security.JwtService;
import com.technovald.security.LoginAttemptService;
import com.technovald.service.AuthCodeService;
import com.technovald.service.EmailNotifier;
import com.technovald.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private JwtService jwtService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthCodeService authCodeService;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private EmailService emailService;
    @Mock private EmailNotifier emailNotifier;
    @Mock private CustomUserDetailsService customUserDetailsService;

    @InjectMocks private AuthServiceImpl authService;

    private Usuario usuario;
    private UserDetails userDetails;

    @BeforeEach
    void setUp() {
        Persona persona = Persona.builder()
                .id(1L)
                .nombre("Ana")
                .email("ana@test.local")
                .build();

        usuario = Usuario.builder()
                .id(7L)
                .username("ana")
                .password("oldHash")
                .rol(RolUsuario.ADMIN)
                .persona(persona)
                .activo(true)
                .emailVerificado(true)
                .intentosFallidosLogin(0)
                .tokenVersion(0)
                .build();

        userDetails = User.withUsername("ana").password("oldHash").roles("ADMIN").build();

        lenient().doAnswer(inv -> {
            ((Runnable) inv.getArgument(0)).run();
            return null;
        }).when(emailNotifier).trasCommit(any());
    }

    @Test
    void loginDevuelveTokenYRegistraExito() {
        Authentication authentication = mock(Authentication.class);
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(usuario));
        when(loginAttemptService.estaBloqueado(usuario)).thenReturn(false);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(userDetails);
        when(jwtService.generateToken(userDetails)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        AuthResponse response = authService.login(
                LoginRequest.builder().username("ana").password("old").build());

        assertEquals("jwt-token", response.getToken());
        assertEquals("ana", response.getUsername());
        assertEquals("ADMIN", response.getRol());
        assertNotNull(response.getExpiracion());
        verify(loginAttemptService).registrarExito(7L);
    }

    @Test
    void loginBloqueadoLanzaAccountLockedException() {
        usuario.setBloqueadoHasta(LocalDateTime.now().plusMinutes(5));
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(usuario));
        when(loginAttemptService.estaBloqueado(usuario)).thenReturn(true);

        assertThrows(AccountLockedException.class, () -> authService.login(
                LoginRequest.builder().username("ana").password("old").build()));

        verifyNoInteractions(authenticationManager);
    }

    @Test
    void loginConCredencialesIncorrectasRegistraFallo() {
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(usuario));
        when(loginAttemptService.estaBloqueado(usuario)).thenReturn(false);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Credenciales inválidas"));

        assertThrows(BadCredentialsException.class, () -> authService.login(
                LoginRequest.builder().username("ana").password("mala").build()));

        verify(loginAttemptService).registrarFallo(7L);
        verify(loginAttemptService, never()).registrarExito(any());
    }

    @Test
    void loginConUsuarioInexistenteLanzaBadCredentials() {
        when(usuarioRepository.findByUsername("fantasma")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class, () -> authService.login(
                LoginRequest.builder().username("fantasma").password("old").build()));

        verifyNoInteractions(authenticationManager, loginAttemptService);
    }

    @Test
    void activateActivaLaCuentaYDevuelveToken() {
        usuario.setEmailVerificado(false);
        usuario.setActivo(false);
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.encode("NuevaClave1!")).thenReturn("newHash");
        when(customUserDetailsService.loadUserByUsername("ana")).thenReturn(userDetails);
        when(jwtService.generateToken(userDetails)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        AuthResponse response = authService.activate(ActivateAccountRequest.builder()
                .username("ana").code("123456").newPassword("NuevaClave1!").build());

        assertEquals("jwt-token", response.getToken());
        assertEquals("newHash", usuario.getPassword());
        assertTrue(usuario.getEmailVerificado());
        assertTrue(usuario.getActivo());
        assertEquals(1, usuario.getTokenVersion().intValue());
        verify(authCodeService).verificarYConsumir(7L, PropositoCodigo.ACTIVACION_CUENTA, "123456");
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void activateConCodigoIncorrectoLanzaInvalidCode() {
        usuario.setEmailVerificado(false);
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(usuario));
        doThrow(new InvalidCodeException()).when(authCodeService)
                .verificarYConsumir(7L, PropositoCodigo.ACTIVACION_CUENTA, "000000");

        assertThrows(InvalidCodeException.class, () -> authService.activate(
                ActivateAccountRequest.builder()
                        .username("ana").code("000000").newPassword("NuevaClave1!").build()));

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void activateDeUnaCuentaYaActivaLanzaBusinessRule() {
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(usuario));

        assertThrows(BusinessRuleException.class, () -> authService.activate(
                ActivateAccountRequest.builder()
                        .username("ana").code("123456").newPassword("NuevaClave1!").build()));

        verifyNoInteractions(authCodeService);
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void resetPasswordCambiaLaClaveYDesbloquea() {
        usuario.setIntentosFallidosLogin(3);
        usuario.setBloqueadoHasta(LocalDateTime.now().plusMinutes(5));
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.encode("NuevaClave1!")).thenReturn("newHash");

        authService.resetPassword(ResetPasswordRequest.builder()
                .username("ana").code("123456").newPassword("NuevaClave1!").build());

        assertEquals("newHash", usuario.getPassword());
        assertEquals(0, usuario.getIntentosFallidosLogin().intValue());
        assertNull(usuario.getBloqueadoHasta());
        assertEquals(1, usuario.getTokenVersion().intValue());
        verify(authCodeService).verificarYConsumir(7L, PropositoCodigo.RESET_PASSWORD, "123456");
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void resetPasswordConCodigoIncorrectoNoGuarda() {
        when(usuarioRepository.findByUsername("ana")).thenReturn(Optional.of(usuario));
        doThrow(new InvalidCodeException()).when(authCodeService)
                .verificarYConsumir(7L, PropositoCodigo.RESET_PASSWORD, "000000");

        assertThrows(InvalidCodeException.class, () -> authService.resetPassword(
                ResetPasswordRequest.builder()
                        .username("ana").code("000000").newPassword("NuevaClave1!").build()));

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void forgotPasswordDeCuentaActivaEmiteUnCodigoDeReseteo() {
        when(usuarioRepository.findByPersonaEmail("ana@test.local")).thenReturn(Optional.of(usuario));
        when(authCodeService.emitir(usuario, PropositoCodigo.RESET_PASSWORD)).thenReturn("112233");

        authService.forgotPassword(
                ForgotPasswordRequest.builder().email(" Ana@Test.Local ").build());

        assertEquals("oldHash", usuario.getPassword());
        assertEquals(0, usuario.getTokenVersion().intValue());
        verify(authCodeService).emitir(usuario, PropositoCodigo.RESET_PASSWORD);
        verify(emailService).sendPasswordResetCodeEmail(
                "ana@test.local", "ana", "Ana", "112233");
        verify(emailService, never()).sendActivationCodeEmail(any(), any(), any(), any());
    }

    @Test
    void forgotPasswordDeCuentaPendienteEmiteUnCodigoDeActivacion() {
        usuario.setEmailVerificado(false);
        usuario.setActivo(false);
        when(usuarioRepository.findByPersonaEmail("ana@test.local")).thenReturn(Optional.of(usuario));
        when(authCodeService.emitir(usuario, PropositoCodigo.ACTIVACION_CUENTA)).thenReturn("445566");

        authService.forgotPassword(
                ForgotPasswordRequest.builder().email("ana@test.local").build());

        verify(authCodeService).emitir(usuario, PropositoCodigo.ACTIVACION_CUENTA);
        verify(emailService).sendActivationCodeEmail(
                "ana@test.local", "ana", "Ana", "445566");
        verify(emailService, never()).sendPasswordResetCodeEmail(any(), any(), any(), any());
    }

    @Test
    void forgotPasswordDeCuentaDadaDeBajaNoHaceNada() {
        usuario.setActivo(false);
        when(usuarioRepository.findByPersonaEmail("ana@test.local")).thenReturn(Optional.of(usuario));

        authService.forgotPassword(
                ForgotPasswordRequest.builder().email("ana@test.local").build());

        verifyNoInteractions(authCodeService, emailService);
    }

    @Test
    void forgotPasswordDeEmailInexistenteNoHaceNada() {
        when(usuarioRepository.findByPersonaEmail("nadie@test.local")).thenReturn(Optional.empty());

        authService.forgotPassword(
                ForgotPasswordRequest.builder().email("nadie@test.local").build());

        verifyNoInteractions(authCodeService, emailService);
    }

    @Test
    void changePasswordActualizaElHashEInvalidaLosTokens() {
        when(usuarioRepository.findByUsernameAndActivoTrue("ana")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("old", "oldHash")).thenReturn(true);
        when(passwordEncoder.matches("NuevaClave1!", "oldHash")).thenReturn(false);
        when(passwordEncoder.encode("NuevaClave1!")).thenReturn("newHash");

        authService.changePassword("ana", ChangePasswordRequest.builder()
                .currentPassword("old").newPassword("NuevaClave1!").build());

        assertEquals("newHash", usuario.getPassword());
        assertEquals(1, usuario.getTokenVersion().intValue());
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void changePasswordRechazaLaActualIncorrecta() {
        when(usuarioRepository.findByUsernameAndActivoTrue("ana")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("mala", "oldHash")).thenReturn(false);

        assertThrows(BusinessRuleException.class, () -> authService.changePassword("ana",
                ChangePasswordRequest.builder()
                        .currentPassword("mala").newPassword("NuevaClave1!").build()));

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void changePasswordRechazaLaNuevaIgualALaActual() {
        when(usuarioRepository.findByUsernameAndActivoTrue("ana")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("old", "oldHash")).thenReturn(true);

        assertThrows(BusinessRuleException.class, () -> authService.changePassword("ana",
                ChangePasswordRequest.builder()
                        .currentPassword("old").newPassword("old").build()));

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void changePasswordRechazaUsuarioInexistente() {
        when(usuarioRepository.findByUsernameAndActivoTrue("fantasma")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> authService.changePassword("fantasma",
                ChangePasswordRequest.builder()
                        .currentPassword("old").newPassword("NuevaClave1!").build()));

        verify(usuarioRepository, never()).save(any(Usuario.class));
    }
}
