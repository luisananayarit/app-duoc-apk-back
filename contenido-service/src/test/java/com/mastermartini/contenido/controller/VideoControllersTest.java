package com.mastermartini.contenido.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.mastermartini.contenido.Dto.VideoDtos.UrlSubidaRequest;
import com.mastermartini.contenido.Dto.VideoDtos.UrlSubidaResponse;
import com.mastermartini.contenido.Dto.VideoDtos.VideoActualizarRequest;
import com.mastermartini.contenido.Dto.VideoDtos.VideoAdminResponse;
import com.mastermartini.contenido.Dto.VideoDtos.VideoCrearRequest;
import com.mastermartini.contenido.Dto.VideoDtos.VideoResponse;
import com.mastermartini.contenido.exception.GlobalExceptionHandler;
import com.mastermartini.contenido.exception.ResourceNotFoundException;
import com.mastermartini.contenido.service.VideoService;

@ExtendWith(MockitoExtension.class)
class VideoControllersTest {

    private static final String KEY = "videos/123e4567-e89b-12d3-a456-426614174000.mp4";
    private static final Instant EXPIRA = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private VideoService service;
    private MockMvc mvc;

    private final VideoAdminResponse admin = new VideoAdminResponse(1L, "Ganache", null, "Chocolatería", KEY, null,
            "crema", "https://s3/v", null, 5, LocalDateTime.now(), LocalDateTime.now(), EXPIRA);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new VideoController(service), new VideoAdminController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void catalogo() throws Exception {
        when(service.listar()).thenReturn(List.of(new VideoResponse(1L, "Ganache", null, "Chocolatería",
                "https://s3/v", null, "crema", 5, LocalDateTime.now(), EXPIRA)));
        when(service.obtener(9L)).thenThrow(new ResourceNotFoundException("El video no existe"));

        mvc.perform(get("/api/videos")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].urlVideo").value("https://s3/v"))
                .andExpect(jsonPath("$[0].videoKey").doesNotExist()); // el cliente no ve keys
        mvc.perform(get("/api/videos/9")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("El video no existe"));
        mvc.perform(post("/api/videos/1/vistas")).andExpect(status().isNoContent());
        verify(service).registrarVista(1L);
    }

    @Test
    void administracion() throws Exception {
        when(service.urlSubida(any(UrlSubidaRequest.class)))
                .thenReturn(new UrlSubidaResponse("https://s3/put", "PUT", "video/mp4", KEY, EXPIRA));
        when(service.crear(any(VideoCrearRequest.class))).thenReturn(admin);
        when(service.listarAdmin()).thenReturn(List.of(admin));
        when(service.masVisto()).thenReturn(Optional.of(admin), Optional.empty());
        when(service.actualizar(eq(1L), any(VideoActualizarRequest.class))).thenReturn(admin);

        mvc.perform(post("/api/admin/videos/url-subida").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"VIDEO\",\"contentType\":\"video/mp4\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.key").value(KEY));
        mvc.perform(post("/api/admin/videos").contentType(MediaType.APPLICATION_JSON)
                .content("{\"titulo\":\"Ganache\",\"categoria\":\"Chocolatería\",\"videoKey\":\"" + KEY
                        + "\",\"miniaturaPredeterminada\":\"crema\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.videoKey").value(KEY));
        mvc.perform(get("/api/admin/videos")).andExpect(status().isOk());
        mvc.perform(get("/api/admin/videos/mas-visto")).andExpect(status().isOk());
        mvc.perform(get("/api/admin/videos/mas-visto")).andExpect(status().isNoContent());
        mvc.perform(patch("/api/admin/videos/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"titulo\":\"Nuevo\"}")).andExpect(status().isOk());
        mvc.perform(delete("/api/admin/videos/1")).andExpect(status().isNoContent());
        verify(service).eliminar(1L);
    }

    @Test
    void publicar_DatosInvalidos_400SinLlamarAlServicio() throws Exception {
        // key inventada por el cliente (ruta fuera de videos/), categoría inexistente, sin título
        mvc.perform(post("/api/admin/videos").contentType(MediaType.APPLICATION_JSON)
                .content("{\"titulo\":\"\",\"categoria\":\"Ferretería\",\"videoKey\":\"../otro/archivo.mp4\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/videos/url-subida").contentType(MediaType.APPLICATION_JSON)
                .content("{\"contentType\":\"video/mp4\"}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).crear(any());
        verify(service, never()).urlSubida(any());
    }
}
