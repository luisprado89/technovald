package com.technovald.service.impl;

import com.technovald.dto.request.ActivateAccountRequest;
import com.technovald.dto.request.ChangePasswordRequest;
import com.technovald.dto.request.ForgotPasswordRequest;
import com.technovald.dto.request.LoginRequest;
import com.technovald.dto.request.ResetPasswordRequest;
import com.technovald.dto.response.AuthResponse;
import com.technovald.entity.Usuario;
import com.technovald.enums.PropositoCodigo;
import com.technovald.exception.AccountLockedException;
import com.technovald.exception.BusinessRuleException;
import com.technovald.exception.InvalidCodeException;
import com.technovald.exception.ResourceNotFoundException;
import com.technovald.repository.mysql.UsuarioRepository;
import com.technovald.security.CustomUserDetailsService;
import com.technovald.security.JwtService;
import com.technovald.security.LoginAttemptService;
import com.technovald.service.AuthCodeService;
import com.technovald.service.AuthService;
import com.technovald.service.EmailNotifier;
import com.technovald.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Implementación de {@link AuthService}.
 *
 * <p>El login se apoya en el {@link AuthenticationManager} y en
 * {@link LoginAttemptService} para bloquear la cuenta tras cinco fallos.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final AuthCodeService authCodeService;
    private final LoginAttemptService loginAttemptService;
    private final EmailService emailService;
    private final EmailNotifier emailNotifier;
    private final CustomUserDetailsService customUserDetailsService;

    @Override
    public AuthResponse login(LoginRequest loginRequest) {
        Usuario usuario = usuarioRepository.findByUsername(loginRequest.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));

        if (loginAttemptService.estaBloqueado(usuario)) {
            throw new AccountLockedException("Cuenta bloqueada temporalmente", usuario.getBloqueadoHasta());
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequest.getUsername(), loginRequest.getPassword()));

            loginAttemptService.registrarExito(usuario.getId());
            return respuesta(usuario, (UserDetails) authentication.getPrincipal());
        } catch (BadCredentialsException e) {
            loginAttemptService.registrarFallo(usuario.getId());
            throw e;
        }
    }

    /**
     * Activa una cuenta pendiente, fija la contraseña y emite un JWT.
     */
    @Override
    @Transactional
    public AuthResponse activate(ActivateAccountRequest request) {
        Usuario usuario = usuarioRepository.findByUsername(request.getUsername())
                .orElseThrow(InvalidCodeException::new);

        if (Boolean.TRUE.equals(usuario.getEmailVerificado())) {
            throw new BusinessRuleException("La cuenta ya está activa");
        }

        authCodeService.verificarYConsumir(
                usuario.getId(), PropositoCodigo.ACTIVACION_CUENTA, request.getCode());

        usuario.setPassword(passwordEncoder.encode(request.getNewPassword()));
        usuario.activar();
        usuario.desbloquear();
        usuario.invalidateTokens();
        usuarioRepository.save(usuario);

        log.info("Cuenta activada para el usuario '{}'", usuario.getUsername());
        return respuesta(usuario, customUserDetailsService.loadUserByUsername(usuario.getUsername()));
    }

    /**
     * Restablece la contraseña con un código y limpia el bloqueo.
     */
    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        Usuario usuario = usuarioRepository.findByUsername(request.getUsername())
                .orElseThrow(InvalidCodeException::new);

        authCodeService.verificarYConsumir(
                usuario.getId(), PropositoCodigo.RESET_PASSWORD, request.getCode());

        usuario.setPassword(passwordEncoder.encode(request.getNewPassword()));
        usuario.desbloquear();
        usuario.invalidateTokens();
        usuarioRepository.save(usuario);

        log.info("Contraseña restablecida para el usuario '{}'", usuario.getUsername());
    }

    /**
     * Emite un código de reseteo (o de activación si la cuenta está pendiente).
     * La respuesta es la misma exista o no la cuenta.
     */
    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequest forgotPasswordRequest) {
        String email = forgotPasswordRequest.getEmail().trim().toLowerCase(Locale.ROOT);

        usuarioRepository.findByPersonaEmail(email).ifPresent(usuario -> {
            if (!Boolean.TRUE.equals(usuario.getActivo())
                    && Boolean.TRUE.equals(usuario.getEmailVerificado())) {
                log.info("Recuperación solicitada para una cuenta dada de baja: {}", email);
                return;
            }

            PropositoCodigo purpose = Boolean.TRUE.equals(usuario.getEmailVerificado())
                    ? PropositoCodigo.RESET_PASSWORD
                    : PropositoCodigo.ACTIVACION_CUENTA;

            // El nombre se lee antes de emitir: emitir limpia el contexto de persistencia.
            String nombre = usuario.getPersona().getNombre();
            String username = usuario.getUsername();
            String codigo = authCodeService.emitir(usuario, purpose);

            if (purpose == PropositoCodigo.RESET_PASSWORD) {
                emailNotifier.trasCommit(() ->
                        emailService.sendPasswordResetCodeEmail(email, username, nombre, codigo));
            } else {
                emailNotifier.trasCommit(() ->
                        emailService.sendActivationCodeEmail(email, username, nombre, codigo));
            }
            log.info("Código de {} emitido para el usuario '{}'", purpose, username);
        });
    }

    /**
     * Cambia la contraseña del usuario autenticado.
     *
     * @param username usuario autenticado extraído del JWT.
     * @param changePasswordRequest DTO con la contraseña actual y la nueva.
     */
    @Override
    @Transactional
    public void changePassword(String username, ChangePasswordRequest changePasswordRequest) {
        Usuario usuario = usuarioRepository.findByUsernameAndActivoTrue(username)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado o inactivo: " + username));

        if (!passwordEncoder.matches(changePasswordRequest.getCurrentPassword(), usuario.getPassword())) {
            throw new BusinessRuleException("La contraseña actual no es correcta");
        }
        if (passwordEncoder.matches(changePasswordRequest.getNewPassword(), usuario.getPassword())) {
            throw new BusinessRuleException("La nueva contraseña debe ser distinta de la actual");
        }

        usuario.setPassword(passwordEncoder.encode(changePasswordRequest.getNewPassword()));
        // Los tokens emitidos antes dejan de valer: habrá que volver a entrar.
        usuario.invalidateTokens();
        usuarioRepository.save(usuario);

        log.info("Contraseña cambiada por el usuario '{}'", username);
    }

    /** Construye la respuesta con un JWT nuevo. */
    private AuthResponse respuesta(Usuario usuario, UserDetails userDetails) {
        return AuthResponse.builder()
                .token(jwtService.generateToken(userDetails))
                .username(usuario.getUsername())
                .rol(usuario.getRol().name())
                .expiracion(LocalDateTime.now().plusSeconds(jwtService.getExpirationSeconds()))
                .build();
    }
}
