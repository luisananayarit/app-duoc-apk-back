package com.mastermartini.identidad.Dto;

import com.mastermartini.identidad.security.ReglasCuenta;
import com.mastermartini.identidad.security.TiposNegocio;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RegisterRequestDto {

    @Schema(description = "Nombre completo", example = "Ana Pérez")
    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 255, message = "El nombre no debe superar 255 caracteres")
    private String nombre;

    @Schema(description = "Correo electrónico válido para iniciar sesión", example = "ana.perez@correo.com")
    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El formato del email no es válido")
    @Size(max = 255, message = "El email no debe superar 255 caracteres")
    private String email;

    @Schema(description = "Teléfono chileno", example = "+56 912345678")
    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = ReglasCuenta.PATRON_TELEFONO, message = "El teléfono debe tener el formato +56 9XXXXXXXX")
    private String telefono;

    @Schema(description = "Tipo de negocio", example = "Pastelería",
            allowableValues = { "Pastelería", "Panadería", "Chocolatería", "Heladería", "Restaurante", "Casino", "Otro" })
    @NotBlank(message = "El tipo de negocio es obligatorio")
    @Pattern(regexp = TiposNegocio.PATRON, message = "Tipo de negocio no válido")
    private String tipoNegocio;

    @Schema(description = "Mínimo 6 caracteres, con al menos una letra y un número", example = "Clave123",
            accessMode = Schema.AccessMode.WRITE_ONLY)
    @NotBlank(message = "La contraseña es obligatoria")
    @Pattern(regexp = ReglasCuenta.PATRON_PASSWORD,
            message = "La contraseña debe tener al menos 6 caracteres, una letra y un número")
    private String password;
}
