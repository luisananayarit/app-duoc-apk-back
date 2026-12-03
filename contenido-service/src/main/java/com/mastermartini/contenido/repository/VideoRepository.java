package com.mastermartini.contenido.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mastermartini.contenido.model.Video;

public interface VideoRepository extends JpaRepository<Video, Long> {

    /** Catálogo: los más nuevos primero. */
    List<Video> findAllByOrderByCreadoEnDescIdDesc();

    /** Para el panel de administración: "Video más visto". */
    Optional<Video> findFirstByOrderByVistasDescIdAsc();

    boolean existsByVideoKey(String videoKey);

    /** Suma una vista en la base (sin leer y reescribir: correcto aunque haya visitas simultáneas). */
    @Modifying(clearAutomatically = true)
    @Query("update Video v set v.vistas = v.vistas + 1 where v.id = :id")
    int sumarVista(@Param("id") Long id);
}
