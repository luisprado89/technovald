package com.technovald.service.impl;

import com.technovald.service.EmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Implementación de {@link EmailService} para el perfil de producción ("prod").
 *
 * <p>
 * Envía correos HTML reales por SMTP (Gmail). Los envíos de códigos son
 * asíncronos para no bloquear la petición.
 * </p>
 */
@Service
@Profile("prod")
@RequiredArgsConstructor
public class EmailServiceSmtpImpl implements EmailService {

    private final JavaMailSender mailSender;

    /** Remitente; coincide con spring.mail.username. */
    @Value("${spring.mail.username}")
    private String fromEmail;

    /**
     * Envía el código de activación.
     *
     * @param email    email del destinatario.
     * @param username nombre de usuario de la cuenta.
     * @param nombre   nombre de pila del destinatario.
     * @param codigo   código de seis dígitos.
     */
    @Async
    @Override
    public void sendActivationCodeEmail(String email, String username, String nombre, String codigo) {
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, "utf-8");

            String html = "<h2>Hola " + HtmlUtils.htmlEscape(nombre) + ",</h2>"
                    + "<p>Tu cuenta de <b>TechNovaLD</b> está pendiente de activación.</p>"
                    + "<p>Tu nombre de usuario es: <b>" + HtmlUtils.htmlEscape(username) + "</b></p>"
                    + "<p>Tu código de activación es: "
                    + "<b style='font-size:20px;'>" + codigo + "</b></p>"
                    + "<p>Caduca en 10 minutos y solo se puede usar una vez. "
                    + "<b>Si solicitas un nuevo código, este dejará de funcionar y solo será válido el último enviado.</b></p>"
                    + "<br><p>Saludos,<br>Equipo de TechNovaLD</p>";

            helper.setFrom(fromEmail);
            helper.setTo(email);
            helper.setSubject("Activa tu cuenta en TechNovaLD");
            helper.setText(html, true);

            mailSender.send(mensaje);
        } catch (MessagingException ex) {
            throw new RuntimeException("Error al enviar el código de activación: " + ex.getMessage(), ex);
        }
    }

    /**
     * Envía el código de restablecimiento.
     *
     * @param email    email del destinatario.
     * @param username nombre de usuario de la cuenta.
     * @param nombre   nombre de pila del destinatario.
     * @param codigo   código de seis dígitos.
     */
    @Async
    @Override
    public void sendPasswordResetCodeEmail(String email, String username, String nombre, String codigo) {
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, "utf-8");

            String html = "<h2>Hola " + HtmlUtils.htmlEscape(nombre) + ",</h2>"
                    + "<p>Has solicitado restablecer tu contraseña en TechNovaLD.</p>"
                    + "<p>Tu nombre de usuario es: <b>" + HtmlUtils.htmlEscape(username) + "</b></p>"
                    + "<p>Tu código de restablecimiento es: "
                    + "<b style='font-size:20px;'>" + codigo + "</b></p>"
                    + "<p>Caduca en 10 minutos y solo se puede usar una vez. "
                    + "<b>Si solicitas un nuevo código, este dejará de funcionar y solo será válido el último enviado.</b></p>"
                    + "<br><p>Saludos,<br>Equipo de TechNovaLD</p>";

            helper.setFrom(fromEmail);
            helper.setTo(email);
            helper.setSubject("Restablece tu contraseña en TechNovaLD");
            helper.setText(html, true);

            mailSender.send(mensaje);
        } catch (MessagingException ex) {
            throw new RuntimeException("Error al enviar el código de reseteo: " + ex.getMessage(), ex);
        }
    }

    /**
     * Notifica la baja de la cuenta. Se mantiene síncrono para que el llamador
     * pueda capturar el fallo sin que la baja ya guardada se revierta.
     */
    @Override
    public void sendBajaCuentaEmail(String email, String nombre, String motivo) {
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, "utf-8");

            String html = "<h2>Hola " + HtmlUtils.htmlEscape(nombre) + ",</h2>"
                    + "<p>Tu cuenta en <b>TechNovaLD</b> ha sido dada de baja.</p>"
                    + "<p><b>Motivo:</b> " + HtmlUtils.htmlEscape(motivo) + "</p>"
                    + "<p>La cuenta queda desactivada; tus datos no se eliminan.</p>"
                    + "<p>Si crees que se trata de un error, contacta con soporte.</p>"
                    + "<br><p>Saludos,<br>Equipo de TechNovaLD</p>";

            helper.setFrom(fromEmail);
            helper.setTo(email);
            helper.setSubject("Baja de tu cuenta en TechNovaLD");
            helper.setText(html, true);

            mailSender.send(mensaje);
        } catch (MessagingException ex) {
            throw new RuntimeException("Error al enviar el email de baja: " + ex.getMessage(), ex);
        }
    }
}