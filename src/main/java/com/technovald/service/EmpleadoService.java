package com.technovald.service;

import com.technovald.dto.request.EmpleadoRegistroRequest;
import com.technovald.dto.request.EmpleadoUpdateRequest;
import com.technovald.dto.response.EmpleadoResponse;
import com.technovald.dto.response.RegistroPendienteResponse;

import java.util.List;

/**
 * Operaciones de gestión de empleados.
 *
 * <p>
 * Estas operaciones las ejecuta el administrador, así que viven separadas de
 * {@link ClienteService}: un cliente se auto-registra, mientras que un empleado
 * lo da de alta otro usuario. Que solo el rol {@code ADMIN} pueda llegar aquí
 * lo decide la cadena de seguridad de
 * {@code com.technovald.config.SecurityConfig}, no el servicio.
 * </p>
 */
public interface EmpleadoService {

    /**
     * Da de alta un empleado con el rol indicado.
     *
     * <p>Crea la persona, su usuario y su perfil de empleado. La cuenta queda
     * pendiente de activación y recibe un código por correo. No emite token:
     * quien llama ya está autenticado.</p>
     *
     * @param empleadoRegistroRequest datos personales y rol del empleado.
     * @return el estado del alta y el username generado.
     * @throws com.technovald.exception.BusinessRuleException si el rol no es
     *         {@code ADMIN} ni {@code TRABAJADOR}, o si el DNI o el email ya
     *         existen.
     */
    RegistroPendienteResponse createEmpleado(EmpleadoRegistroRequest empleadoRegistroRequest);

    /**
     * Devuelve el directorio completo de empleados, ordenado por id.
     *
     * @return todos los empleados, en orden de alta.
     */
    List<EmpleadoResponse> getAllEmpleados();

    /**
     * Devuelve un empleado activo por su identificador.
     *
     * @param id identificador del perfil de empleado.
     * @return los datos del empleado.
     * @throws com.technovald.exception.ResourceNotFoundException si no existe
     *         ningún empleado activo con ese id.
     */
    EmpleadoResponse getEmpleadoById(Long id);

    /**
     * Actualiza nombre, apellido, email, teléfono, dirección y rol.
     *
     * @throws com.technovald.exception.ResourceNotFoundException si no existe.
     * @throws com.technovald.exception.BusinessRuleException si el rol no es
     *         válido o si el email pertenece a otra persona.
     */
    EmpleadoResponse updateEmpleado(Long id, EmpleadoUpdateRequest empleadoUpdateRequest);

    /**
     * Baja lógica: desactiva el empleado, la persona y el usuario.
     */
    void desactivarEmpleado(Long id);

    /**
     * Reactiva el empleado, la persona y el usuario.
     */
    void reactivarEmpleado(Long id);

    /**
     * Emite un código de reseteo y lo envía al correo del empleado.
     *
     * @param id identificador del empleado.
     */
    void resetPassword(Long id);
}