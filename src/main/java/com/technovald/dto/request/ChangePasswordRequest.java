package com.technovald.dto.request;

import com.technovald.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

/** Cambio de contraseña de un usuario autenticado. */
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ChangePasswordRequest {

    /** Contraseña actual para verificar la identidad. */
    @NotBlank(message = "La contraseña actual es obligatoria")
    private String currentPassword;

    /** Nueva contraseña elegida por el usuario. */
    @NotBlank(message = "La nueva contraseña es obligatoria")
    @StrongPassword
    private String newPassword;
}
