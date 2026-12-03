package com.mastermartini.identidad.Dto;

import com.mastermartini.identidad.security.ReglasCuenta;
import com.mastermartini.identidad.security.TiposNegocio;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(description = "Campos omitidos o null no se modifican.")
public class PerfilPatchRequestDto {

    @Pattern(regexp = ReglasCuenta.PATRON_TELEFONO, message = "El teléfono debe tener el formato +56 9XXXXXXXX")
    private String telefono;

    @Pattern(regexp = TiposNegocio.PATRON, message = "Tipo de negocio no válido")
    private String tipoNegocio;
}
