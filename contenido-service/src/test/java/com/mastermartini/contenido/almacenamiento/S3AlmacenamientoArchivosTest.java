package com.mastermartini.contenido.almacenamiento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Firmar una URL no requiere conexión: se usa un S3Presigner real con credenciales falsas.
 * Las consultas al bucket (HEAD) se simulan.
 */
class S3AlmacenamientoArchivosTest {

    private static final Instant AHORA = Instant.parse("2026-12-02T10:00:00Z");

    private S3Client s3;
    private S3Presigner presigner;
    private S3AlmacenamientoArchivos almacenamiento;

    @BeforeEach
    void setUp() {
        s3 = mock(S3Client.class);
        presigner = S3Presigner.builder().region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("AKIAEJEMPLOFALSO1234", "claveSecretaFalsaSoloParaTests")))
                .build();
        almacenamiento = new S3AlmacenamientoArchivos(s3, presigner, "bucket-de-prueba",
                Duration.ofMinutes(60), Duration.ofMinutes(15), Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    @AfterEach
    void cerrar() {
        presigner.close();
    }

    @Test
    void urlParaLeer_FirmadaYConVencimiento() {
        AlmacenamientoArchivos.UrlFirmada url = almacenamiento.urlParaLeer("videos/a.mp4");

        assertTrue(url.url().startsWith("https://bucket-de-prueba.s3.amazonaws.com/videos/a.mp4?"), url.url());
        assertTrue(url.url().contains("X-Amz-Signature="));
        assertTrue(url.url().contains("X-Amz-Expires=3600"));
        assertEquals(AHORA.plus(Duration.ofMinutes(60)), url.expiraEn());
    }

    @Test
    void urlParaSubir_FirmaElContentType() {
        AlmacenamientoArchivos.UrlFirmada url = almacenamiento.urlParaSubir("videos/a.mp4", "video/mp4");

        assertTrue(url.url().contains("X-Amz-Expires=900"));
        assertTrue(url.url().contains("content-type"), "El Content-Type debe quedar firmado: " + url.url());
        assertEquals(AHORA.plus(Duration.ofMinutes(15)), url.expiraEn());
    }

    @Test
    void consultar_ExisteNoExisteYError() {
        when(s3.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(1234L).contentType("video/mp4").build())
                .thenThrow(NoSuchKeyException.builder().build())
                .thenThrow((S3Exception) S3Exception.builder().statusCode(404).build())
                .thenThrow((S3Exception) S3Exception.builder().statusCode(403).build());

        assertEquals(1234L, almacenamiento.consultar("videos/a.mp4").orElseThrow().bytes());
        assertTrue(almacenamiento.consultar("videos/b.mp4").isEmpty());
        assertTrue(almacenamiento.consultar("videos/c.mp4").isEmpty());
        // Sin permiso (403): es un error real, no "no existe".
        assertThrows(S3Exception.class, () -> almacenamiento.consultar("videos/d.mp4"));
    }

    @Test
    void sinBucket_NoArranca() {
        assertThrows(IllegalArgumentException.class, () -> new S3AlmacenamientoArchivos(s3, presigner, " ", 60, 15));
    }
}
