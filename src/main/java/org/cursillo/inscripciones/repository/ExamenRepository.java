package org.cursillo.inscripciones.repository;

import org.cursillo.commons.entities.Examenes.Examen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExamenRepository extends JpaRepository<Examen, Integer> {

    Optional<Examen> findByIdExamenAndActivoTrue(Integer idExamen);
}
