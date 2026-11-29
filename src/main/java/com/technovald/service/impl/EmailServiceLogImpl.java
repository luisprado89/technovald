package com.technovald.service.impl;

import com.technovald.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Implementación de {@link EmailService} para el perfil de desarrollo ("dev").
 * Simula el envío imprimiendo el contenido del correo en la consola.
 */
@Service
@Profile("dev")
@Slf4j
public class EmailServiceLogImpl implements EmailService {

    @Override
    public void sendActivationCodeEmail(String email, String username, String nombre, String codigo) {
        log.info("""
                === EMAIL SIMULADO (DEV) ===
                To: {}
                Subject: Activa tu cuenta en TechNovaLD
                Body: Hola {},
                      Tu nombre de usuario es: {}
                      Tu código de activación es: {}
                      Caduca en 10 minutos y solo se puede usar una vez.
                      Si solicitas un nuevo código, este dejará de funcionar y solo será válido el último enviado.
                ============================""", email, nombre, username, codigo);
    }

    @Override
    public void sendPasswordResetCodeEmail(String email, String username, String nombre, String codigo) {
        log.info("""
                === EMAIL SIMULADO (DEV) ===
                To: {}
                Subject: Restablece tu contraseña en TechNovaLD
                Body: Hola {},
                      Tu nombre de usuario es: {}
                      Tu código de restablecimiento es: {}
                      Caduca en 10 minutos y solo se puede usar una vez.
                      Si solicitas un nuevo código, este dejará de funcionar y solo será válido el último enviado.
                ============================""", email, nombre, username, codigo);
    }

    @Override
    public void sendBajaCuentaEmail(String email, String nombre, String motivo) {
        log.info("""
                === EMAIL SIMULADO (DEV) ===
                To: {}
                Subject: Baja de tu cuenta en TechNovaLD
                Body: Hola {},
                      Tu cuenta en TechNovaLD ha sido dada de baja.
                      Motivo: {}
                      La cuenta queda desactivada; tus datos no se eliminan.
                      Si crees que se trata de un error, contacta con soporte.
                ============================""", email, nombre, motivo);
    }
}