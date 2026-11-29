package com.technovald.controller;

import com.technovald.dto.request.ActivateAccountRequest;
import com.technovald.dto.request.ChangePasswordRequest;
import com.technovald.dto.request.ForgotPasswordRequest;
import com.technovald.dto.request.LoginRequest;
import com.technovald.dto.request.ResetPasswordRequest;
import com.technovald.dto.response.AuthResponse;
import com.technovald.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST de autenticación.
 *
 * <p>Login, recuperación, activación y reseteo son públicos; el cambio de
 * contraseña exige token.</p>
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * Inicia sesión y devuelve el token.
     *
     * @param loginRequest credenciales del usuario.
     * @return el token y los datos del usuario autenticado.
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest loginRequest) {
        return ResponseEntity.ok(authService.login(loginRequest));
    }

    /**
     * Inicia el proceso de recuperación.
     *
     * <p>Responde siempre 204 para no revelar si el email existe. Si la cuenta
     * está activa recibe un código de reseteo; si está pendiente, uno de activación.</p>
     *
     * @param forgotPasswordRequest DTO con el email a recuperar.
     * @return respuesta vacía (204).
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest forgotPasswordRequest) {
        authService.forgotPassword(forgotPasswordRequest);
        return ResponseEntity.noContent().build();
    }

    /**
     * Activa una cuenta pendiente con el código recibido.
     *
     * @param request username, código y nueva contraseña.
     * @return el token del usuario ya activado.
     */
    @PostMapping("/activate")
    public ResponseEntity<AuthResponse> activate(@Valid @RequestBody ActivateAccountRequest request) {
        return ResponseEntity.ok(authService.activate(request));
    }

    /**
     * Restablece la contraseña con un código.
     *
     * @param request username, código y nueva contraseña.
     * @return respuesta vacía (204).
     */
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.noContent().build();
    }

    /**
     * Cambia la contraseña del usuario autenticado.
     *
     * <p>El username se extrae del JWT. Al cambiarla, se invalidan los tokens
     * anteriores.</p>
     *
     * @param userDetails usuario autenticado extraído del JWT.
     * @param changePasswordRequest DTO con la contraseña actual y la nueva.
     * @return respuesta vacía (204).
     */
    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal UserDetails userDetails,
                                               @Valid @RequestBody ChangePasswordRequest changePasswordRequest) {
        authService.changePassword(userDetails.getUsername(), changePasswordRequest);
        return ResponseEntity.noContent().build();
    }
}
