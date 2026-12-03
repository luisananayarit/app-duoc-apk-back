package com.mastermartini.contenido.esquema;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import com.mastermartini.contenido.model.Video;
import com.mastermartini.contenido.repository.VideoRepository;

import jakarta.persistence.EntityManager;

/**
 * Comprueba que sql/02_crear_tabla_video.sql coincide con la entidad Video
 * (Hibernate valida el esquema como en producción) y prueba las consultas del repositorio.
 * Usa H2 en modo MySQL, sin depender de un MySQL instalado.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:contenido;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:sql/02_crear_tabla_video.sql",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EsquemaContenidoTest {

    @Autowired
    private VideoRepository repo;
    @Autowired
    private EntityManager em;

    @Test
    void ordenVistasYMasVisto() {
        Video viejo = repo.saveAndFlush(video("videos/a.mp4", LocalDateTime.of(2026, 12, 1, 9, 0)));
        Video nuevo = repo.saveAndFlush(video("videos/b.mp4", LocalDateTime.of(2026, 12, 2, 9, 0)));

        assertEquals(nuevo.getId(), repo.findAllByOrderByCreadoEnDescIdDesc().get(0).getId());

        assertEquals(1, repo.sumarVista(viejo.getId()));
        assertEquals(1, repo.sumarVista(viejo.getId()));
        assertEquals(0, repo.sumarVista(999L));
        em.clear();
        assertEquals(2, repo.findById(viejo.getId()).orElseThrow().getVistas());
        assertEquals(viejo.getId(), repo.findFirstByOrderByVistasDescIdAsc().orElseThrow().getId());
        assertEquals(true, repo.existsByVideoKey("videos/b.mp4"));
    }

    @Test
    void rechazaDuplicadosYValoresFueraDeLista() {
        repo.saveAndFlush(video("videos/dup.mp4", LocalDateTime.now()));
        assertThrows(DataIntegrityViolationException.class,
                () -> repo.saveAndFlush(video("videos/dup.mp4", LocalDateTime.now())));
    }

    @Test
    void rechazaCategoriaInexistente() {
        Video v = video("videos/c.mp4", LocalDateTime.now());
        v.setCategoria("Ferretería");
        assertThrows(DataIntegrityViolationException.class, () -> repo.saveAndFlush(v));
    }

    @Test
    void rechazaMiniaturaPredeterminadaInexistente() {
        Video v = video("videos/d.mp4", LocalDateTime.now());
        v.setMiniaturaPredeterminada("pizza");
        assertThrows(DataIntegrityViolationException.class, () -> repo.saveAndFlush(v));
    }

    private static Video video(String key, LocalDateTime fecha) {
        Video v = new Video();
        v.setTitulo("Crema batida");
        v.setCategoria("Cremas y rellenos");
        v.setVideoKey(key);
        v.setMiniaturaPredeterminada("crema");
        v.setCreadoEn(fecha);
        v.setActualizadoEn(fecha);
        return v;
    }
}
