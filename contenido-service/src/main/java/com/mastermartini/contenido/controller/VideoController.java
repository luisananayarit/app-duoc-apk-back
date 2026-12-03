package com.mastermartini.contenido.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mastermartini.contenido.Dto.VideoDtos.VideoResponse;
import com.mastermartini.contenido.service.VideoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/videos")
@RequiredArgsConstructor
@Tag(name = "Videos", description = "Catálogo para clientes y administradores (requiere sesión)")
public class VideoController {

    private final VideoService videoService;

    @GetMapping
    @Operation(summary = "Catálogo de videos", description = "Más nuevos primero. Las URLs vencen en urlExpiraEn: si vencen, volver a pedir el catálogo.")
    public List<VideoResponse> listar() {
        return videoService.listar();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Un video con URLs nuevas", description = "Útil para renovar una URL vencida antes de reproducir.")
    public VideoResponse obtener(@PathVariable("id") Long id) {
        return videoService.obtener(id);
    }

    @PostMapping("/{id}/vistas")
    @Operation(summary = "Sumar una vista", description = "La app lo llama al empezar a reproducir.")
    public ResponseEntity<Void> registrarVista(@PathVariable("id") Long id) {
        videoService.registrarVista(id);
        return ResponseEntity.noContent().build();
    }
}
