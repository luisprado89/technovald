package com.technovald.service;

/** Envío de correos de la aplicación. */
public interface EmailService {

    /**
     * Envía el código de activación de una cuenta pendiente.
     *
     * @param email    email del destinatario.
     * @param username nombre de usuario de la cuenta.
     * @param nombre   nombre de pila del destinatario.
     * @param codigo   código de seis dígitos.
     */
    void sendActivationCodeEmail(String email, String username, String nombre, String codigo);

    /**
     * Envía el código para restablecer la contraseña.
     *
     * @param email    email del destinatario.
     * @param username nombre de usuario de la cuenta.
     * @param nombre   nombre de pila del destinatario.
     * @param codigo   código de seis dígitos.
     */
    void sendPasswordResetCodeEmail(String email, String username, String nombre, String codigo);

    /**
     * Notifica al cliente que su cuenta ha sido dada de baja.
     *
     * @param email  email del destinatario.
     * @param nombre nombre de pila del destinatario.
     * @param motivo motivo indicado por el cliente.
     */
    void sendBajaCuentaEmail(String email, String nombre, String motivo);
}
