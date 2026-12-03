package com.mastermartini.identidad.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class PerfilResponseDto {
    private final Long id;
    private final String nombre;
    private final String email;
    private final String telefono;
    private final String tipoNegocio;
    /** "CLIENTE" o "ADMINISTRADOR": la app decide qué pantallas mostrar. */
    private final String role;
}
