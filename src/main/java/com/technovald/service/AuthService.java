package com.technovald.service;

import com.technovald.dto.request.ActivateAccountRequest;
import com.technovald.dto.request.ChangePasswordRequest;
import com.technovald.dto.request.ForgotPasswordRequest;
import com.technovald.dto.request.LoginRequest;
import com.technovald.dto.request.ResetPasswordRequest;
import com.technovald.dto.response.AuthResponse;

/** Operaciones de autenticación: login, activación, reseteo y cambio de contraseña. */
public interface AuthService {

    /**
     * Autentica a un usuario y devuelve un JWT.
     *
     * @param loginRequest credenciales de acceso.
     * @return el token y los datos del usuario.
     */
    AuthResponse login(LoginRequest loginRequest);

    /**
     * Emite un código de activación o de reseteo y lo envía por correo.
     * No revela si el email está registrado.
     *
     * @param forgotPasswordRequest email de la cuenta.
     */
    void forgotPassword(ForgotPasswordRequest forgotPasswordRequest);

    /**
     * Activa una cuenta pendiente con el código recibido.
     *
     * @param request username, código y nueva contraseña.
     * @return el token y los datos del usuario ya activado.
     */
    AuthResponse activate(ActivateAccountRequest request);

    /**
     * Restablece la contraseña con el código recibido y desbloquea la cuenta.
     *
     * @param request username, código y nueva contraseña.
     */
    void resetPassword(ResetPasswordRequest request);

    /**
     * Cambia la contraseña del usuario autenticado e invalida sus tokens.
     *
     * @param username usuario autenticado.
     * @param changePasswordRequest contraseña actual y nueva.
     */
    void changePassword(String username, ChangePasswordRequest changePasswordRequest);
}
