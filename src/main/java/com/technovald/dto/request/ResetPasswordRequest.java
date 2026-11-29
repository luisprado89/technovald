package com.technovald.dto.request;

import com.technovald.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.*;

/** Restablecimiento de contraseña con el código recibido por correo. */
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ResetPasswordRequest {

    /** Username de la cuenta. */
    @NotBlank(message = "El username es obligatorio")
    private String username;

    /** Código de seis dígitos. */
    @NotBlank(message = "El código es obligatorio")
    @Pattern(regexp = "^\\d{6}$", message = "El código debe tener seis dígitos")
    private String code;

    /** Contraseña elegida por el usuario. */
    @NotBlank(message = "La nueva contraseña es obligatoria")
    @StrongPassword
    private String newPassword;
}
