package com.mastermartini.identidad.security;

import java.util.List;

/** Tipos de negocio que ofrece la app al registrarse (deben coincidir con la app Android). */
public final class TiposNegocio {
    public static final List<String> VALIDOS = List.of(
            "Pastelería", "Panadería", "Chocolatería", "Heladería", "Restaurante", "Casino", "Otro");
    /** Expresión para @Pattern: exactamente uno de los valores válidos. */
    public static final String PATRON = "Pastelería|Panadería|Chocolatería|Heladería|Restaurante|Casino|Otro";

    private TiposNegocio() {
    }
}
