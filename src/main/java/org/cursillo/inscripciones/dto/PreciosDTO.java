package org.cursillo.inscripciones.dto;

/**
 * Precio de inscribirse a una materia y a un examen (montoBase de los conceptos "materia" y "examen").
 * null si el concepto no está configurado.
 */
public record PreciosDTO(Integer materia, Integer examen) {
}
