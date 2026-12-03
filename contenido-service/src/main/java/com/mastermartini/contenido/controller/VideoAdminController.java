package com.mastermartini.contenido.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mastermartini.contenido.Dto.VideoDtos.UrlSubidaRequest;
import com.mastermartini.contenido.Dto.VideoDtos.UrlSubidaResponse;
import com.mastermartini.contenido.Dto.VideoDtos.VideoActualizarRequest;
import com.mastermartini.contenido.Dto.VideoDtos.VideoAdminResponse;
import com.mastermartini.contenido.Dto.VideoDtos.VideoCrearRequest;
import com.mastermartini.contenido.service.VideoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/videos")
@RequiredArgsConstructor
@Tag(name = "Videos (administración)", description = "Publicar, editar y quitar videos. Requiere rol ADMINISTRADOR.")
public class VideoAdminController {

    private final VideoService videoService;

    @PostMapping("/url-subida")
    @Operation(summary = "1) Pedir URL para subir a S3",
            description = "Devuelve una URL PUT temporal y la key. La app sube el archivo directo a S3 y luego llama a POST /api/admin/videos.")
    public UrlSubidaResponse urlSubida(@Valid @RequestBody UrlSubidaRequest pedido) {
        return videoService.urlSubida(pedido);
    }

    @PostMapping
    @Operation(summary = "2) Publicar el video ya subido", description = "Comprueba en S3 que el archivo existe, es MP4 y pesa como máximo 500 MB.")
    public ResponseEntity<VideoAdminResponse> crear(@Valid @RequestBody VideoCrearRequest pedido) {
        return ResponseEntity.status(HttpStatus.CREATED).body(videoService.crear(pedido));
    }

    @GetMapping
    @Operation(summary = "Listado para administrar (incluye keys de S3)")
    public List<VideoAdminResponse> listar() {
        return videoService.listarAdmin();
    }

    @GetMapping("/mas-visto")
    @Operation(summary = "Video más visto (panel)", description = "204 si aún no hay videos.")
    public ResponseEntity<VideoAdminResponse> masVisto() {
        return videoService.masVisto().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Editar datos o reemplazar el archivo", description = "Solo cambia los campos enviados.")
    public VideoAdminResponse actualizar(@PathVariable("id") Long id, @Valid @RequestBody VideoActualizarRequest pedido) {
        return videoService.actualizar(id, pedido);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Quitar del catálogo", description = "No borra el archivo de S3.")
    public ResponseEntity<Void> eliminar(@PathVariable("id") Long id) {
        videoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
