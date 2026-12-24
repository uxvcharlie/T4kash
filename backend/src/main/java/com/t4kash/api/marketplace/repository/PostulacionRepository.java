package com.t4kash.api.marketplace.repository;

import com.t4kash.api.marketplace.entity.Postulacion;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostulacionRepository extends JpaRepository<Postulacion, Integer> {
    List<Postulacion> findByIdTareaOrderByFechaPostulacionDescIdPostulacionDesc(
            Integer idTarea,
            Pageable pageable
    );

    /** Solo los ids: la postulacion se lee despues de bloquear, para no decidir con datos viejos. */
    Optional<ApplicationKeysProjection> findKeysByIdPostulacion(Integer idPostulacion);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT postulacion FROM Postulacion postulacion WHERE postulacion.idPostulacion = :idPostulacion")
    Optional<Postulacion> findByIdForUpdate(@Param("idPostulacion") Integer idPostulacion);

    boolean existsByIdTareaAndEstadoPostulacion(Integer idTarea, String estadoPostulacion);

    boolean existsByIdTareaAndIdEstudiante(Integer idTarea, Integer idEstudiante);

    List<Postulacion> findByIdTareaAndEstadoPostulacionAndIdPostulacionNot(
            Integer idTarea,
            String estadoPostulacion,
            Integer idPostulacion
    );

    Optional<Postulacion>
    findFirstByIdTareaAndIdEstudianteOrderByNumeroIntentoDesc(
            Integer idTarea,
            Integer idEstudiante
    );

    List<Postulacion>
    findByIdEstudianteOrderByFechaPostulacionDescIdPostulacionDesc(
            Integer idEstudiante,
            Pageable pageable
    );

    List<Postulacion>
    findByIdEstudianteAndEstadoPostulacion(
            Integer idEstudiante,
            String estadoPostulacion
    );

    List<Postulacion>
    findByIdTareaAndEstadoPostulacion(
            Integer idTarea,
            String estadoPostulacion
    );
}
