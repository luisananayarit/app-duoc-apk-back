package com.mastermartini.contenido.almacenamiento;

import java.time.Instant;
import java.util.Optional;

/**
 * Acceso a los archivos del bucket. La implementación real es S3; en los tests se reemplaza
 * por un doble, así el servicio se prueba sin AWS.
 */
public interface AlmacenamientoArchivos {

    /** URL temporal para que la app suba un archivo con PUT y el Content-Type indicado. */
    UrlFirmada urlParaSubir(String key, String contentType);

    /** URL temporal para que la app descargue o reproduzca un archivo. */
    UrlFirmada urlParaLeer(String key);

    /** Datos del objeto si existe en el bucket; vacío si no se subió. */
    Optional<InfoObjeto> consultar(String key);

    record UrlFirmada(String url, Instant expiraEn) {
    }

    record InfoObjeto(long bytes, String contentType) {
    }
}
