package com.mastermartini.contenido.almacenamiento;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/**
 * Implementación con Amazon S3. El bucket es privado: la app solo recibe URLs prefirmadas
 * que vencen. Las credenciales vienen del rol de la EC2 (LabInstanceProfile), no del código.
 */
@Component
public class S3AlmacenamientoArchivos implements AlmacenamientoArchivos {

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;
    private final Duration duracionLectura;
    private final Duration duracionSubida;
    private final Clock reloj;

    @Autowired
    public S3AlmacenamientoArchivos(S3Client s3, S3Presigner presigner,
            @Value("${mastermartini.s3.bucket}") String bucket,
            @Value("${mastermartini.s3.minutos-lectura:60}") long minutosLectura,
            @Value("${mastermartini.s3.minutos-subida:15}") long minutosSubida) {
        this(s3, presigner, bucket, Duration.ofMinutes(minutosLectura), Duration.ofMinutes(minutosSubida),
                Clock.systemUTC());
    }

    S3AlmacenamientoArchivos(S3Client s3, S3Presigner presigner, String bucket,
            Duration duracionLectura, Duration duracionSubida, Clock reloj) {
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalArgumentException("Falta S3_BUCKET");
        }
        this.s3 = s3;
        this.presigner = presigner;
        this.bucket = bucket;
        this.duracionLectura = duracionLectura;
        this.duracionSubida = duracionSubida;
        this.reloj = reloj;
    }

    @Override
    public UrlFirmada urlParaSubir(String key, String contentType) {
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(bucket).key(key).contentType(contentType).build();
        var firmada = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(duracionSubida).putObjectRequest(put).build());
        return new UrlFirmada(firmada.url().toString(), Instant.now(reloj).plus(duracionSubida));
    }

    @Override
    public UrlFirmada urlParaLeer(String key) {
        GetObjectRequest get = GetObjectRequest.builder().bucket(bucket).key(key).build();
        var firmada = presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(duracionLectura).getObjectRequest(get).build());
        return new UrlFirmada(firmada.url().toString(), Instant.now(reloj).plus(duracionLectura));
    }

    @Override
    public Optional<InfoObjeto> consultar(String key) {
        try {
            HeadObjectResponse head = s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
            return Optional.of(new InfoObjeto(head.contentLength(), head.contentType()));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (S3Exception e) {
            // HEAD de un objeto inexistente responde 404 sin cuerpo (no siempre NoSuchKey).
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }
}
