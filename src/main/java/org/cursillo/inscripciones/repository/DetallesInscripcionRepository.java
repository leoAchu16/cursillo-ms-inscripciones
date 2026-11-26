package org.cursillo.inscripciones.repository;

import org.cursillo.commons.entities.Inscripciones.DetallesInscripcion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.cursillo.inscripciones.dto.AlumnoInscriptoDTO;

import java.util.List;
import java.util.Set;

public interface DetallesInscripcionRepository extends JpaRepository<DetallesInscripcion, Integer> {

    // Materias en las que el alumno ya está inscripto (inscripciones activas, pagadas o no).
    // excluir: inscripción que no se cuenta (la que se está editando); 0 para contar todas
    @Query("select d.materia.idMateria from DetalleMateria d where d.activo = true and d.inscripcion.activo = true "
            + "and d.inscripcion.alumno.idUsuario = :idAlumno and d.inscripcion.idInscripcion <> :excluir")
    Set<Integer> materiasInscriptas(@Param("idAlumno") Integer idAlumno, @Param("excluir") Integer excluir);

    // Exámenes en los que el alumno ya está inscripto, con el mismo criterio
    @Query("select d.examen.idExamen from DetalleExamen d where d.activo = true and d.inscripcion.activo = true "
            + "and d.inscripcion.alumno.idUsuario = :idAlumno and d.inscripcion.idInscripcion <> :excluir")
    Set<Integer> examenesInscriptos(@Param("idAlumno") Integer idAlumno, @Param("excluir") Integer excluir);

    // Alumnos con alguna inscripción activa a la materia, sin repetir y por nombre
    @Query("select new org.cursillo.inscripciones.dto.AlumnoInscriptoDTO("
            + "a.idUsuario, a.nombre, a.email, a.telefono, min(i.fechaInscripcion)) "
            + "from DetalleMateria d join d.inscripcion i join i.alumno a "
            + "where d.activo = true and i.activo = true and d.materia.idMateria = :idMateria "
            + "group by a.idUsuario, a.nombre, a.email, a.telefono "
            + "order by lower(a.nombre), a.idUsuario")
    List<AlumnoInscriptoDTO> alumnosDeMateria(@Param("idMateria") Integer idMateria);
}
