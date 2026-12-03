package com.mastermartini.identidad.security;

/** Reglas de datos compartidas con la app Android. */
public final class ReglasCuenta {
    /** Teléfono chileno: "+56 9" y 8 dígitos (la app envía "+56 912345678"). */
    public static final String PATRON_TELEFONO = "^\\+56 ?9\\d{8}$";
    /** Mínimo 6 caracteres, con al menos una letra y un número (igual que la app). */
    public static final String PATRON_PASSWORD = "^(?=.*\\p{L})(?=.*\\d).{6,}$";

    private ReglasCuenta() {
    }
}
