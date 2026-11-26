package org.cursillo.inscripciones.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cursillo.commons.dto.InscripcionDTO;
import org.cursillo.commons.entities.Enums.EstadoPago;
import org.cursillo.inscripciones.dto.AlumnoInscriptoDTO;
import org.cursillo.inscripciones.dto.AplicarDescuentoDTO;
import org.cursillo.inscripciones.dto.PreciosDTO;
import org.cursillo.inscripciones.exception.NotFoundException;
import org.cursillo.inscripciones.security.UsuarioActual;
import org.cursillo.inscripciones.service.InscripcionService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/inscripciones")
@RequiredArgsConstructor
public class InscripcionController {

    private final InscripcionService service;
    private final UsuarioActual usuarioActual;

    /**
     * Crea una inscripcion.
     * 
     * @param dto El DTO con los datos de la inscripcion a crear.
     * @return La inscripcion creada.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('SECRETARIA', 'ALUMNO')")
    public ResponseEntity<InscripcionDTO> create(@RequestBody @Valid InscripcionDTO dto) {
        log.info("POST /inscripciones - creando inscripcion");
        InscripcionDTO creada = service.crearInscripcion(dto);
        URI location = URI.create("/inscripciones/" + creada.getIdInscripcion());
        return ResponseEntity.created(location).body(creada);
    }

    /**
     * Actualiza una inscripcion.
     * 
     * @param idInscripcion El ID de la inscripcion a actualizar.
     * @param dto           El DTO con los datos actualizados de la inscripcion.
     * @return Retorna 200 Created con la inscripcion actualizada.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SECRETARIA')")
    public ResponseEntity<InscripcionDTO> update(@PathVariable("id") Integer idInscripcion, @RequestBody @Valid InscripcionDTO dto) {
        log.info("PUT /inscripciones/" + idInscripcion + " - actualizando inscripcion");
        InscripcionDTO actualizado = service.actualizarInscripcion(idInscripcion, dto);
        return ResponseEntity.ok(actualizado);
    }

    /**
     * Aplica (o quita, con idDescuento null) un descuento a una inscripción pendiente y recalcula su total.
     *
     * @param idInscripcion El ID de la inscripcion.
     * @return Retorna 200 OK con la inscripcion actualizada; 409 si ya está pagada.
     */
    @PatchMapping("/{id}/descuento")
    @PreAuthorize("hasRole('SECRETARIA')")
    public ResponseEntity<InscripcionDTO> aplicarDescuento(@PathVariable("id") Integer idInscripcion,
            @RequestBody AplicarDescuentoDTO body) {
        log.info("PATCH /inscripciones/{}/descuento - descuento {}", idInscripcion, body.idDescuento());
        return ResponseEntity.ok(service.aplicarDescuento(idInscripcion, body.idDescuento()));
    }

    /**
     * Alumnos inscriptos a una materia (sin repetir, sin datos de pago).
     * El profesor solo puede pedir los de sus materias; secretaría, los de todas.
     *
     * @param idMateria El ID de la materia.
     * @return Retorna 200 OK con la lista; 404 si la materia no existe o no es del profesor.
     */
    @GetMapping("/materia/{idMateria}/alumnos")
    @PreAuthorize("hasAnyRole('SECRETARIA', 'PROFESOR')")
    public ResponseEntity<List<AlumnoInscriptoDTO>> alumnosDeMateria(@PathVariable Integer idMateria) {
        log.info("GET /inscripciones/materia/{}/alumnos", idMateria);
        return ResponseEntity.ok(service.alumnosDeMateria(idMateria));
    }

    /**
     * Precio de inscribirse a una materia y a un examen.
     * Lo usa la pantalla de inscripción del alumno, que no puede leer los conceptos.
     *
     * @return Retorna 200 OK con { materia, examen }; null si un concepto no está configurado.
     */
    @GetMapping("/precios")
    @PreAuthorize("hasAnyRole('SECRETARIA', 'ALUMNO', 'PROFESOR')")
    public ResponseEntity<PreciosDTO> precios() {
        log.info("GET /inscripciones/precios");
        return ResponseEntity.ok(service.precios());
    }

    /**
     * Obtiene una inscripcion por ID.
     * 
     * @param idInscripcion El ID de la inscripcion a obtener.
     * @return Retorna 200 OK con la inscripcion solicitada.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SECRETARIA', 'ALUMNO', 'PROFESOR')")
    public ResponseEntity<InscripcionDTO> getById(@PathVariable("id") Integer idInscripcion) {
        log.info("GET /inscripciones/" + idInscripcion + " - obteniendo inscripcion");
        InscripcionDTO inscripcion = service.obtenerPorId(idInscripcion);
        // El chequeo va acá y no en el service porque obtenerPorId está cacheado (@Cacheable):
        // la caché es compartida entre usuarios. Se responde 404 para no revelar que existe.
        if (usuarioActual.esSoloAlumno() && !usuarioActual.esDuenho(inscripcion.getIdAlumno()))
            throw new NotFoundException("Inscripcion no encontrada.");
        return ResponseEntity.ok(inscripcion);
    }

    /**
     * Lista todas las inscripciones.
     * 
     * @param nombreAlumno El nombre del alumno a buscar. Si se proporciona, se
     *                     buscaran las inscripciones del alumno.
     * @param estadoPago   Filtra por estado de pago (PENDIENTE o PAGADO). Opcional.
     * @param pageable     La informacion de paginacion.
     * @return Retorna 200 OK con una pagina de inscripciones.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('SECRETARIA', 'ALUMNO', 'PROFESOR')")
    public ResponseEntity<Page<InscripcionDTO>> getAll(
            @RequestParam(required = false) String nombreAlumno,
            @RequestParam(required = false) EstadoPago estadoPago,
            @ParameterObject Pageable pageable) {
        log.info("GET /inscripciones - listando inscripciones (pagina: {}, tamaño: {})", pageable.getPageNumber(), pageable.getPageSize());
        Page<InscripcionDTO> page = service.listarInscripciones(nombreAlumno, estadoPago, pageable);

        return ResponseEntity.ok(page);
    }

    /**
     * Elimina una inscripcion.
     * 
     * @param idInscripcion El ID de la inscripcion a eliminar.
     * @return Retorna 204 No Content si la inscripcion fue eliminada exitosamente.
     */
    @DeleteMapping("/{id}")
    // Un alumno puede cancelar las suyas mientras estén pendientes (lo controla el service)
    @PreAuthorize("hasAnyRole('SECRETARIA', 'ALUMNO')")
    public ResponseEntity<Void> delete(@PathVariable("id") Integer idInscripcion) {
        log.info("DELETE /inscripciones/" + idInscripcion + " - eliminando inscripcion");
        service.eliminarInscripcion(idInscripcion);
        return ResponseEntity.noContent().build();
    }

}
