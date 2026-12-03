package com.mastermartini.contenido.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.mastermartini.contenido.Dto.VideoDtos.TipoArchivo;
import com.mastermartini.contenido.Dto.VideoDtos.UrlSubidaRequest;
import com.mastermartini.contenido.Dto.VideoDtos.UrlSubidaResponse;
import com.mastermartini.contenido.Dto.VideoDtos.VideoActualizarRequest;
import com.mastermartini.contenido.Dto.VideoDtos.VideoAdminResponse;
import com.mastermartini.contenido.Dto.VideoDtos.VideoCrearRequest;
import com.mastermartini.contenido.Dto.VideoDtos.VideoResponse;
import com.mastermartini.contenido.almacenamiento.AlmacenamientoArchivos;
import com.mastermartini.contenido.almacenamiento.AlmacenamientoArchivos.InfoObjeto;
import com.mastermartini.contenido.almacenamiento.AlmacenamientoArchivos.UrlFirmada;
import com.mastermartini.contenido.exception.BadRequestException;
import com.mastermartini.contenido.exception.ConflictException;
import com.mastermartini.contenido.exception.ResourceNotFoundException;
import com.mastermartini.contenido.model.Video;
import com.mastermartini.contenido.repository.VideoRepository;

@ExtendWith(MockitoExtension.class)
class VideoServiceTest {

    static final String VIDEO_KEY = "videos/123e4567-e89b-12d3-a456-426614174000.mp4";
    static final String VIDEO_KEY_2 = "videos/223e4567-e89b-12d3-a456-426614174000.mp4";
    static final String MINI_KEY = "miniaturas/123e4567-e89b-12d3-a456-426614174000.jpg";
    private static final Instant EXPIRA = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private VideoRepository repo;
    @Mock
    private AlmacenamientoArchivos s3;
    @InjectMocks
    private VideoService service;

    @BeforeEach
    void urlsFirmadas() {
        lenient().when(s3.urlParaLeer(anyString()))
                .thenAnswer(i -> new UrlFirmada("https://s3/" + i.getArgument(0) + "?X-Amz-Signature=x", EXPIRA));
        lenient().when(repo.saveAndFlush(any(Video.class))).thenAnswer(i -> {
            Video v = i.getArgument(0);
            if (v.getId() == null) {
                v.setId(10L);
            }
            return v;
        });
    }

    // ---------- Catálogo ----------

    @Test
    void listar_DevuelveUrlsPrefirmadasSinKeys() {
        Video conFoto = video(1L, VIDEO_KEY);
        conFoto.setMiniaturaKey(MINI_KEY);
        Video conImagenDeLaApp = video(2L, VIDEO_KEY_2);
        conImagenDeLaApp.setMiniaturaPredeterminada("crema");
        when(repo.findAllByOrderByCreadoEnDescIdDesc()).thenReturn(List.of(conFoto, conImagenDeLaApp));

        List<VideoResponse> lista = service.listar();

        assertEquals(2, lista.size());
        assertTrue(lista.get(0).urlVideo().contains(VIDEO_KEY));
        assertTrue(lista.get(0).urlMiniatura().contains(MINI_KEY));
        assertNull(lista.get(1).urlMiniatura());
        assertEquals("crema", lista.get(1).miniaturaPredeterminada());
        assertEquals(EXPIRA, lista.get(0).urlExpiraEn());
    }

    @Test
    void obtener_ExisteYNoExiste() {
        when(repo.findById(1L)).thenReturn(Optional.of(video(1L, VIDEO_KEY)));
        when(repo.findById(2L)).thenReturn(Optional.empty());

        assertEquals("Ganache brillante", service.obtener(1L).titulo());
        assertThrows(ResourceNotFoundException.class, () -> service.obtener(2L));
    }

    @Test
    void registrarVista_SumaOFallaSiNoExiste() {
        when(repo.sumarVista(1L)).thenReturn(1);
        when(repo.sumarVista(2L)).thenReturn(0);

        service.registrarVista(1L);
        assertThrows(ResourceNotFoundException.class, () -> service.registrarVista(2L));
    }

    // ---------- URL de subida ----------

    @Test
    void urlSubida_Video_GeneraKeyPropia() {
        when(s3.urlParaSubir(anyString(), anyString())).thenReturn(new UrlFirmada("https://s3/put", EXPIRA));

        UrlSubidaResponse r = service.urlSubida(new UrlSubidaRequest(TipoArchivo.VIDEO, " Video/MP4 "));

        assertTrue(r.key().matches("^videos/[0-9a-f-]{36}\\.mp4$"));
        assertEquals("PUT", r.metodo());
        assertEquals("video/mp4", r.contentType());
        verify(s3).urlParaSubir(r.key(), "video/mp4");
    }

    @Test
    void urlSubida_Miniatura_UsaLaExtensionDelTipo() {
        when(s3.urlParaSubir(anyString(), anyString())).thenReturn(new UrlFirmada("https://s3/put", EXPIRA));

        assertTrue(service.urlSubida(new UrlSubidaRequest(TipoArchivo.MINIATURA, "image/png")).key().endsWith(".png"));
        assertTrue(service.urlSubida(new UrlSubidaRequest(TipoArchivo.MINIATURA, "image/webp")).key().endsWith(".webp"));
    }

    @Test
    void urlSubida_RechazaTiposNoPermitidos() {
        assertThrows(BadRequestException.class,
                () -> service.urlSubida(new UrlSubidaRequest(TipoArchivo.VIDEO, "video/quicktime")));
        assertThrows(BadRequestException.class,
                () -> service.urlSubida(new UrlSubidaRequest(TipoArchivo.MINIATURA, "image/gif")));
        verify(s3, never()).urlParaSubir(anyString(), anyString());
    }

    // ---------- Publicar ----------

    @Test
    void crear_ConVideoSubido_Publica() {
        when(s3.consultar(VIDEO_KEY)).thenReturn(Optional.of(new InfoObjeto(1_000_000, "video/mp4")));
        when(s3.consultar(MINI_KEY)).thenReturn(Optional.of(new InfoObjeto(50_000, "image/jpeg")));

        VideoAdminResponse r = service.crear(new VideoCrearRequest(" Ganache brillante ", "  ", "Chocolatería",
                VIDEO_KEY, MINI_KEY, "crema"));

        assertEquals(10L, r.id());
        assertEquals("Ganache brillante", r.titulo());
        assertNull(r.descripcion());
        assertEquals(MINI_KEY, r.miniaturaKey());
        assertNull(r.miniaturaPredeterminada()); // la foto subida tiene prioridad
        assertEquals(0, r.vistas());
    }

    @Test
    void crear_ConImagenDeLaApp() {
        when(s3.consultar(VIDEO_KEY)).thenReturn(Optional.of(new InfoObjeto(10, "video/mp4")));

        VideoAdminResponse r = service.crear(new VideoCrearRequest("Tarta", "Paso a paso", "Tortas y pasteles",
                VIDEO_KEY, null, "hojaldre"));

        assertEquals("hojaldre", r.miniaturaPredeterminada());
        assertNull(r.urlMiniatura());
    }

    @Test
    void crear_RechazaArchivoAusenteGrandeONoMp4() {
        when(s3.consultar(VIDEO_KEY)).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> service.crear(pedido(VIDEO_KEY)));

        when(s3.consultar(VIDEO_KEY)).thenReturn(Optional.of(new InfoObjeto(600L * 1024 * 1024, "video/mp4")));
        assertThrows(BadRequestException.class, () -> service.crear(pedido(VIDEO_KEY)));

        when(s3.consultar(VIDEO_KEY)).thenReturn(Optional.of(new InfoObjeto(10, "image/png")));
        assertThrows(BadRequestException.class, () -> service.crear(pedido(VIDEO_KEY)));

        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void crear_RechazaMiniaturaInvalida() {
        when(s3.consultar(VIDEO_KEY)).thenReturn(Optional.of(new InfoObjeto(10, "video/mp4")));

        when(s3.consultar(MINI_KEY)).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> service.crear(pedidoConMiniatura()));
        when(s3.consultar(MINI_KEY)).thenReturn(Optional.of(new InfoObjeto(6L * 1024 * 1024, "image/jpeg")));
        assertThrows(BadRequestException.class, () -> service.crear(pedidoConMiniatura()));
        when(s3.consultar(MINI_KEY)).thenReturn(Optional.of(new InfoObjeto(10, "video/mp4")));
        assertThrows(BadRequestException.class, () -> service.crear(pedidoConMiniatura()));
    }

    @Test
    void crear_VideoYaPublicado_Conflicto() {
        when(repo.existsByVideoKey(VIDEO_KEY)).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.crear(pedido(VIDEO_KEY)));
    }

    // ---------- Administrar ----------

    @Test
    void listarAdminYMasVisto() {
        when(repo.findAllByOrderByCreadoEnDescIdDesc()).thenReturn(List.of(video(1L, VIDEO_KEY)));
        when(repo.findFirstByOrderByVistasDescIdAsc()).thenReturn(Optional.of(video(1L, VIDEO_KEY)));

        assertEquals(VIDEO_KEY, service.listarAdmin().get(0).videoKey());
        assertEquals(1L, service.masVisto().orElseThrow().id());
    }

    @Test
    void actualizar_CambiaSoloLoEnviado() {
        Video v = video(1L, VIDEO_KEY);
        v.setMiniaturaKey(MINI_KEY);
        when(repo.findById(1L)).thenReturn(Optional.of(v));

        VideoAdminResponse r = service.actualizar(1L, new VideoActualizarRequest(" Nuevo título ", "", "Cremas y rellenos",
                null, null, null));

        assertEquals("Nuevo título", r.titulo());
        assertNull(r.descripcion());
        assertEquals("Cremas y rellenos", r.categoria());
        assertEquals(VIDEO_KEY, r.videoKey());
        assertEquals(MINI_KEY, r.miniaturaKey()); // no se tocó la miniatura
    }

    @Test
    void actualizar_ReemplazaArchivoYMiniatura() {
        when(repo.findById(1L)).thenReturn(Optional.of(video(1L, VIDEO_KEY)));
        when(s3.consultar(VIDEO_KEY_2)).thenReturn(Optional.of(new InfoObjeto(10, "video/mp4")));

        VideoAdminResponse r = service.actualizar(1L, new VideoActualizarRequest(null, null, null,
                VIDEO_KEY_2, null, "chocolateria"));

        assertEquals(VIDEO_KEY_2, r.videoKey());
        assertEquals("chocolateria", r.miniaturaPredeterminada());
        ArgumentCaptor<Video> guardado = ArgumentCaptor.forClass(Video.class);
        verify(repo).saveAndFlush(guardado.capture());
        // La fecha de actualización se renueva; la de creación no cambia.
        assertTrue(!guardado.getValue().getActualizadoEn().equals(LocalDateTime.of(2026, 12, 2, 10, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 2, 10, 0), guardado.getValue().getCreadoEn());
    }

    @Test
    void actualizar_Errores() {
        when(repo.findById(1L)).thenReturn(Optional.of(video(1L, VIDEO_KEY)));
        when(repo.findById(2L)).thenReturn(Optional.empty());
        when(repo.existsByVideoKey(VIDEO_KEY_2)).thenReturn(true);
        VideoActualizarRequest vacio = new VideoActualizarRequest(null, null, null, null, null, null);

        assertThrows(ResourceNotFoundException.class, () -> service.actualizar(2L, vacio));
        assertThrows(BadRequestException.class, () -> service.actualizar(1L,
                new VideoActualizarRequest("   ", null, null, null, null, null)));
        assertThrows(ConflictException.class, () -> service.actualizar(1L,
                new VideoActualizarRequest(null, null, null, VIDEO_KEY_2, null, null)));
    }

    @Test
    void eliminar_QuitaDelCatalogo() {
        Video v = video(1L, VIDEO_KEY);
        when(repo.findById(1L)).thenReturn(Optional.of(v));
        when(repo.findById(2L)).thenReturn(Optional.empty());

        service.eliminar(1L);
        verify(repo).delete(v);
        assertThrows(ResourceNotFoundException.class, () -> service.eliminar(2L));
    }

    private static VideoCrearRequest pedido(String key) {
        return new VideoCrearRequest("Ganache", null, "Chocolatería", key, null, null);
    }

    private static VideoCrearRequest pedidoConMiniatura() {
        return new VideoCrearRequest("Ganache", null, "Chocolatería", VIDEO_KEY, MINI_KEY, null);
    }

    static Video video(Long id, String key) {
        Video v = new Video();
        v.setId(id);
        v.setTitulo("Ganache brillante");
        v.setDescripcion("Paso a paso");
        v.setCategoria("Chocolatería");
        v.setVideoKey(key);
        v.setVistas(3);
        v.setCreadoEn(LocalDateTime.of(2026, 12, 2, 10, 0));
        v.setActualizadoEn(LocalDateTime.of(2026, 12, 2, 10, 0));
        return v;
    }
}
