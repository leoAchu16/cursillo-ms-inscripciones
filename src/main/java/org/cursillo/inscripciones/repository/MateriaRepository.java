package org.cursillo.inscripciones.repository;

import org.cursillo.commons.entities.Materias.Materia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MateriaRepository extends JpaRepository<Materia, Integer> {

    Optional<Materia> findByIdMateriaAndActivoTrue(Integer idMateria);
}
