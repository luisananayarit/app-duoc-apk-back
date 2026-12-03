package com.mastermartini.contenido.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Video del catálogo. El archivo MP4 vive en S3 (bucket privado); aquí solo se guarda su key.
 * La app recibe siempre URLs prefirmadas temporales, nunca acceso directo al bucket.
 */
@Entity
@Table(name = "video")
@Getter
@Setter
@NoArgsConstructor
public class Video {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(length = 1000)
    private String descripcion;

    // Ver CategoriasVideo
    @Column(nullable = false, length = 50)
    private String categoria;

    // Ubicación del MP4 en S3: videos/<uuid>.mp4
    @Column(name = "video_key", nullable = false, unique = true)
    private String videoKey;

    // Miniatura subida a S3 (miniaturas/<uuid>.jpg|png|webp) o una de las imágenes de la app.
    @Column(name = "miniatura_key")
    private String miniaturaKey;

    @Column(name = "miniatura_predeterminada", length = 30)
    private String miniaturaPredeterminada;

    @Column(nullable = false)
    private long vistas;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;
}
