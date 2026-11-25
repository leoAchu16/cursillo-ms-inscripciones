package org.cursillo.inscripciones.repository;

import org.cursillo.commons.entities.Enums.EstadoPago;
import org.cursillo.commons.entities.Inscripciones.Inscripcion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.Optional;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Integer> {
    // esto busca inscripciones por id y activo true
    Optional<Inscripcion> findByIdInscripcionAndActivoTrue(Integer idInscripcion);

    // esto busca inscripciones de alumnos por nombre y estado de pago con paginacion
    Page<Inscripcion> findByAlumnoNombreContainingIgnoreCaseAndEstadoPagoInAndActivoTrue(
            String nombre, Collection<EstadoPago> estados, Pageable pageable);

    Page<Inscripcion> findByEstadoPagoInAndActivoTrue(Collection<EstadoPago> estados, Pageable pageable);

    // esto busca las inscripciones activas de un alumno (por su idUsuario) con paginacion
    Page<Inscripcion> findByAlumno_IdUsuarioAndEstadoPagoInAndActivoTrue(
            Integer idAlumno, Collection<EstadoPago> estados, Pageable pageable);
}
