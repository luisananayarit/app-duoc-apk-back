package com.mastermartini.contenido.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import com.mastermartini.contenido.model.ReglasVideo;
import com.mastermartini.contenido.model.Video;
import com.mastermartini.contenido.repository.VideoRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class VideoService {

    /** Tipos de archivo aceptados y la extensión con que se guardan en el bucket. */
    private static final Map<String, String> EXTENSION_MINIATURA =
            Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");
    private static final String TIPO_VIDEO = "video/mp4";

    private final VideoRepository videoRepository;
    private final AlmacenamientoArchivos almacenamiento;

    // ---------- Cliente y administrador ----------

    @Transactional(readOnly = true)
    public List<VideoResponse> listar() {
        return videoRepository.findAllByOrderByCreadoEnDescIdDesc().stream().map(this::aRespuesta).toList();
    }

    @Transactional(readOnly = true)
    public VideoResponse obtener(Long id) {
        return aRespuesta(buscar(id));
    }

    @Transactional
    public void registrarVista(Long id) {
        if (videoRepository.sumarVista(id) == 0) {
            throw new ResourceNotFoundException("El video no existe");
        }
    }

    // ---------- Solo administrador ----------

    public UrlSubidaResponse urlSubida(UrlSubidaRequest pedido) {
        String contentType = pedido.contentType().trim().toLowerCase();
        String key;
        if (pedido.tipo() == TipoArchivo.VIDEO) {
            if (!TIPO_VIDEO.equals(contentType)) {
                throw new BadRequestException("El video debe ser MP4 (video/mp4)");
            }
            key = "videos/" + UUID.randomUUID() + ".mp4";
        } else {
            String extension = EXTENSION_MINIATURA.get(contentType);
            if (extension == null) {
                throw new BadRequestException("La miniatura debe ser JPG, PNG o WEBP");
            }
            key = "miniaturas/" + UUID.randomUUID() + "." + extension;
        }
        UrlFirmada url = almacenamiento.urlParaSubir(key, contentType);
        return new UrlSubidaResponse(url.url(), "PUT", contentType, key, url.expiraEn());
    }

    @Transactional(readOnly = true)
    public List<VideoAdminResponse> listarAdmin() {
        return videoRepository.findAllByOrderByCreadoEnDescIdDesc().stream().map(this::aRespuestaAdmin).toList();
    }

    @Transactional(readOnly = true)
    public Optional<VideoAdminResponse> masVisto() {
        return videoRepository.findFirstByOrderByVistasDescIdAsc().map(this::aRespuestaAdmin);
    }

    @Transactional
    public VideoAdminResponse crear(VideoCrearRequest pedido) {
        if (videoRepository.existsByVideoKey(pedido.videoKey())) {
            throw new ConflictException("Ese archivo de video ya está publicado");
        }
        verificarVideoSubido(pedido.videoKey());
        Video video = new Video();
        video.setTitulo(pedido.titulo().trim());
        video.setDescripcion(textoOpcional(pedido.descripcion()));
        video.setCategoria(pedido.categoria());
        video.setVideoKey(pedido.videoKey());
        aplicarMiniatura(video, pedido.miniaturaKey(), pedido.miniaturaPredeterminada());
        LocalDateTime ahora = ahora();
        video.setCreadoEn(ahora);
        video.setActualizadoEn(ahora);
        return aRespuestaAdmin(videoRepository.saveAndFlush(video));
    }

    @Transactional
    public VideoAdminResponse actualizar(Long id, VideoActualizarRequest pedido) {
        Video video = buscar(id);
        if (pedido.titulo() != null) {
            if (pedido.titulo().isBlank()) {
                throw new BadRequestException("El título no puede quedar vacío");
            }
            video.setTitulo(pedido.titulo().trim());
        }
        if (pedido.descripcion() != null) {
            video.setDescripcion(textoOpcional(pedido.descripcion()));
        }
        if (pedido.categoria() != null) {
            video.setCategoria(pedido.categoria());
        }
        if (pedido.videoKey() != null && !pedido.videoKey().equals(video.getVideoKey())) {
            if (videoRepository.existsByVideoKey(pedido.videoKey())) {
                throw new ConflictException("Ese archivo de video ya está publicado");
            }
            verificarVideoSubido(pedido.videoKey());
            video.setVideoKey(pedido.videoKey());
        }
        if (pedido.miniaturaKey() != null || pedido.miniaturaPredeterminada() != null) {
            aplicarMiniatura(video, pedido.miniaturaKey(), pedido.miniaturaPredeterminada());
        }
        video.setActualizadoEn(ahora());
        return aRespuestaAdmin(videoRepository.saveAndFlush(video));
    }

    /** Quita el video del catálogo. El archivo en S3 no se borra (se puede volver a publicar). */
    @Transactional
    public void eliminar(Long id) {
        videoRepository.delete(buscar(id));
    }

    // ---------- Apoyo ----------

    private Video buscar(Long id) {
        return videoRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("El video no existe"));
    }

    private void verificarVideoSubido(String key) {
        InfoObjeto info = almacenamiento.consultar(key)
                .orElseThrow(() -> new BadRequestException("El video todavía no está en S3. Súbelo y vuelve a intentar"));
        if (info.bytes() > ReglasVideo.MAX_BYTES_VIDEO) {
            throw new BadRequestException("El video supera el máximo de 500 MB");
        }
        if (!TIPO_VIDEO.equalsIgnoreCase(String.valueOf(info.contentType()))) {
            throw new BadRequestException("El archivo subido no es un MP4");
        }
    }

    private void aplicarMiniatura(Video video, String miniaturaKey, String predeterminada) {
        if (miniaturaKey != null) {
            InfoObjeto info = almacenamiento.consultar(miniaturaKey)
                    .orElseThrow(() -> new BadRequestException("La miniatura todavía no está en S3"));
            if (info.bytes() > ReglasVideo.MAX_BYTES_MINIATURA) {
                throw new BadRequestException("La miniatura supera el máximo de 5 MB");
            }
            if (!EXTENSION_MINIATURA.containsKey(String.valueOf(info.contentType()).toLowerCase())) {
                throw new BadRequestException("La miniatura subida no es JPG, PNG o WEBP");
            }
            video.setMiniaturaKey(miniaturaKey);
            video.setMiniaturaPredeterminada(null);
        } else {
            video.setMiniaturaKey(null);
            video.setMiniaturaPredeterminada(predeterminada);
        }
    }

    private VideoResponse aRespuesta(Video v) {
        UrlFirmada urlVideo = almacenamiento.urlParaLeer(v.getVideoKey());
        return new VideoResponse(v.getId(), v.getTitulo(), v.getDescripcion(), v.getCategoria(),
                urlVideo.url(), urlMiniatura(v), v.getMiniaturaPredeterminada(), v.getVistas(),
                v.getCreadoEn(), urlVideo.expiraEn());
    }

    private VideoAdminResponse aRespuestaAdmin(Video v) {
        UrlFirmada urlVideo = almacenamiento.urlParaLeer(v.getVideoKey());
        return new VideoAdminResponse(v.getId(), v.getTitulo(), v.getDescripcion(), v.getCategoria(),
                v.getVideoKey(), v.getMiniaturaKey(), v.getMiniaturaPredeterminada(),
                urlVideo.url(), urlMiniatura(v), v.getVistas(), v.getCreadoEn(), v.getActualizadoEn(),
                urlVideo.expiraEn());
    }

    private String urlMiniatura(Video v) {
        return v.getMiniaturaKey() == null ? null : almacenamiento.urlParaLeer(v.getMiniaturaKey()).url();
    }

    private static String textoOpcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private static LocalDateTime ahora() {
        return LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC);
    }
}
