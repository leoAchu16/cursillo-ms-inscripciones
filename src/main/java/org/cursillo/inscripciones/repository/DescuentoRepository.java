package org.cursillo.inscripciones.repository;

import org.cursillo.commons.entities.descuentos.Descuento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DescuentoRepository extends JpaRepository<Descuento, Integer> {
    Optional<Descuento> findByIdDescuentoAndActivoTrue(Integer idDescuento);

    Page<Descuento> findByActivoTrue(Pageable pageable);

    Page<Descuento> findByNombreContainingIgnoreCaseAndActivoTrue(String nombre, Pageable pageable);

    // Nombre ya usado por otro descuento activo, sin distinguir mayúsculas ni espacios de los extremos.
    // excluir: el que se está editando; 0 al crear
    @Query("select count(d) > 0 from Descuento d where d.activo = true "
            + "and lower(trim(d.nombre)) = lower(trim(:nombre)) and d.idDescuento <> :excluir")
    boolean existeNombre(@Param("nombre") String nombre, @Param("excluir") Integer excluir);
}
