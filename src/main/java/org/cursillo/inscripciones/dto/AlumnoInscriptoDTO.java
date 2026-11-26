package org.cursillo.inscripciones.dto;

import java.time.LocalDate;

/**
 * Alumno inscripto a una materia, para el profesor que la dicta.
 * Sin montos ni estado de pago: eso lo gestiona secretaría.
 *
 * @param fechaInscripcion la de su primera inscripción activa a la materia
 */
public record AlumnoInscriptoDTO(Integer idAlumno, String nombre, String email, String telefono,
                                 LocalDate fechaInscripcion) {
}
