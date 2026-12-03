package com.mastermartini.contenido.Dto;

import java.time.Instant;
import java.time.LocalDateTime;

import com.mastermartini.contenido.model.ReglasVideo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos que viajan entre la app y contenido-service. */
public final class VideoDtos {

    private VideoDtos() {
    }

    /** Lo que ve el cliente: URLs temporales, nunca keys del bucket. */
    @Schema(description = "Video del catálogo con URLs prefirmadas (vencen en urlExpiraEn)")
    public record VideoResponse(
            Long id,
            String titulo,
            String descripcion,
            String categoria,
            String urlVideo,
            String urlMiniatura,
            @Schema(description = "chocolateria | crema | hojaldre (imagen incluida en la app) o null")
            String miniaturaPredeterminada,
            long vistas,
            LocalDateTime creadoEn,
            Instant urlExpiraEn) {
    }

    /** Vista del administrador: además incluye las keys de S3. */
    public record VideoAdminResponse(
            Long id,
            String titulo,
            String descripcion,
            String categoria,
            String videoKey,
            String miniaturaKey,
            String miniaturaPredeterminada,
            String urlVideo,
            String urlMiniatura,
            long vistas,
            LocalDateTime creadoEn,
            LocalDateTime actualizadoEn,
            Instant urlExpiraEn) {
    }

    public enum TipoArchivo {
        VIDEO, MINIATURA
    }

    @Schema(description = "Pedido de URL para subir un archivo directo a S3 con PUT")
    public record UrlSubidaRequest(
            @NotNull(message = "Indica el tipo: VIDEO o MINIATURA") TipoArchivo tipo,
            @Schema(example = "video/mp4", description = "VIDEO: video/mp4. MINIATURA: image/jpeg, image/png o image/webp")
            @NotBlank(message = "Indica el contentType") String contentType) {
    }

    @Schema(description = "Subir con: PUT urlSubida, cabecera Content-Type igual a contentType, cuerpo = archivo")
    public record UrlSubidaResponse(String urlSubida, String metodo, String contentType, String key, Instant expiraEn) {
    }

    public record VideoCrearRequest(
            @NotBlank(message = "El título es obligatorio")
            @Size(max = 150, message = "El título no debe superar 150 caracteres") String titulo,
            @Size(max = 1000, message = "La descripción no debe superar 1000 caracteres") String descripcion,
            @NotBlank(message = "La categoría es obligatoria")
            @Pattern(regexp = ReglasVideo.PATRON_CATEGORIA, message = "Categoría no válida") String categoria,
            @Schema(description = "key devuelta por url-subida (tipo VIDEO), ya subido a S3")
            @NotBlank(message = "Falta el video")
            @Pattern(regexp = ReglasVideo.PATRON_VIDEO_KEY, message = "videoKey no válida") String videoKey,
            @Pattern(regexp = ReglasVideo.PATRON_MINIATURA_KEY, message = "miniaturaKey no válida") String miniaturaKey,
            @Pattern(regexp = ReglasVideo.PATRON_MINIATURA_PREDETERMINADA, message = "Miniatura no válida")
            String miniaturaPredeterminada) {
    }

    @Schema(description = "Solo se cambian los campos enviados (no null)")
    public record VideoActualizarRequest(
            @Size(min = 1, max = 150, message = "El título debe tener entre 1 y 150 caracteres") String titulo,
            @Size(max = 1000, message = "La descripción no debe superar 1000 caracteres") String descripcion,
            @Pattern(regexp = ReglasVideo.PATRON_CATEGORIA, message = "Categoría no válida") String categoria,
            @Schema(description = "Reemplaza el archivo de video por otro ya subido")
            @Pattern(regexp = ReglasVideo.PATRON_VIDEO_KEY, message = "videoKey no válida") String videoKey,
            @Pattern(regexp = ReglasVideo.PATRON_MINIATURA_KEY, message = "miniaturaKey no válida") String miniaturaKey,
            @Pattern(regexp = ReglasVideo.PATRON_MINIATURA_PREDETERMINADA, message = "Miniatura no válida")
            String miniaturaPredeterminada) {
    }
}
