package com.mastermartini.contenido.model;

/** Valores permitidos para videos (deben coincidir con la app Android). */
public final class ReglasVideo {

    /** Categorías del formulario de la app (mismo orden que en Android). */
    public static final String PATRON_CATEGORIA =
            "Tortas y pasteles|Queques y bizcochos|Postres y flanes|Tartas y kuchenes|Galletas y alfajores"
            + "|Chocolatería|Cremas y rellenos|Masas de hoja|Panadería|Decoración|Otro";

    /** Imágenes incluidas en la app (res/drawable) que se pueden usar como miniatura. */
    public static final String PATRON_MINIATURA_PREDETERMINADA = "chocolateria|crema|hojaldre";

    /** Keys que genera el propio servicio: el cliente nunca elige rutas del bucket. */
    public static final String PATRON_VIDEO_KEY =
            "^videos/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.mp4$";
    public static final String PATRON_MINIATURA_KEY =
            "^miniaturas/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)$";

    /** Límites de tamaño comprobados al registrar (la URL prefirmada PUT no puede limitarlos). */
    public static final long MAX_BYTES_VIDEO = 500L * 1024 * 1024;
    public static final long MAX_BYTES_MINIATURA = 5L * 1024 * 1024;

    private ReglasVideo() {
    }
}
