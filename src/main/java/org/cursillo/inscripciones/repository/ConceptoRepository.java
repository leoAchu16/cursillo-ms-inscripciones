package org.cursillo.inscripciones.repository;

import org.cursillo.commons.entities.Conceptos.Concepto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConceptoRepository extends JpaRepository<Concepto, Integer> {
    // Solo activos; si hay varios con el mismo nombre se toma el primero, igual que en ms-facturas
    Optional<Concepto> findFirstByNombreIgnoreCaseAndActivoTrueOrderByIdConcepto(String nombre);
}
