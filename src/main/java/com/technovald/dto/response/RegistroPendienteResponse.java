package com.technovald.dto.response;

import lombok.*;

/** Respuesta de un alta que queda pendiente de activación por código. */
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class RegistroPendienteResponse {

    /** Estado de un alta que aún no se ha activado. */
    public static final String ESTADO_PENDIENTE = "PENDIENTE_ACTIVACION";

    /** Mensaje común para el usuario. */
    public static final String MENSAJE = "Revisa tu correo para activar la cuenta";

    /** Id del perfil creado (cliente o empleado). */
    private Long id;

    /** Nombre de pila. */
    private String nombre;

    /** Apellidos. */
    private String apellido;

    /** Username generado. */
    private String username;

    /** Rol asignado. */
    private String rol;

    /** Estado del alta. */
    private String estado;

    /** Mensaje para el usuario. */
    private String mensaje;
}
