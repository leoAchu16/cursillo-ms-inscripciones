package org.cursillo.inscripciones.service;

import org.cursillo.commons.entities.Conceptos.Concepto;
import org.cursillo.commons.entities.Enums.TipoInscripcion;
import org.cursillo.commons.entities.Usuarios.Alumno;
import org.cursillo.commons.entities.descuentos.Descuento;
import org.cursillo.inscripciones.exception.NotFoundException;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;

import org.cursillo.inscripciones.exception.BadRequestException;
import org.cursillo.commons.dto.DetallesInscripcionDTO;
import org.cursillo.commons.dto.InscripcionDTO;
import org.cursillo.commons.entities.Enums.EstadoPago;
import org.cursillo.commons.entities.Inscripciones.DetalleExamen;
import org.cursillo.commons.entities.Inscripciones.DetalleMateria;
import org.cursillo.commons.entities.Inscripciones.DetallesInscripcion;
import org.cursillo.commons.entities.Inscripciones.Inscripcion;
import org.cursillo.inscripciones.exception.BusinessException;
import org.cursillo.inscripciones.exception.ForbiddenException;
import org.cursillo.inscripciones.security.UsuarioActual;
import org.cursillo.inscripciones.mapper.InscripcionMapper;
import org.cursillo.inscripciones.repository.*;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class InscripcionService {
    private final InscripcionRepository inscripcionRepo;
    private final InscripcionMapper inscripcionMapper;

    private final MateriaRepository materiaRepo;
    private final ExamenRepository examenRepo;

    private final AlumnoRepository alumnoRepo;

    private final ConceptoRepository conceptoRepo;
    private final DescuentoRepository descuentoRepo;

    private final CacheManager cacheManager;
    private final UsuarioActual usuarioActual;
    private static final String DOMINIO = "inscripciones";

    @Transactional
    @CachePut(cacheNames = "inscripciones", key = "'id:'+ #result.idInscripcion")
    public InscripcionDTO crearInscripcion(InscripcionDTO dto) {
        log.debug("Iniciando creacion de inscripcion para el alumno con ID: {}", dto.getIdAlumno());

        // Validaciones basicas
        if (dto.getIdAlumno() == null)
            throw new BadRequestException("La inscripcion debe tener un alumno.");
        if (dto.getDetallesInscripcion() == null || dto.getDetallesInscripcion().isEmpty())
            throw new BadRequestException("La inscripcion debe tener al menos un detalle.");

        // Un alumno solo puede inscribirse a sí mismo, y no decide precios ni datos de pago:
        // la secretaria es quien gestiona el pago (facturación).
        if (usuarioActual.esSoloAlumno()) {
            if (!usuarioActual.esDuenho(dto.getIdAlumno()))
                throw new ForbiddenException("Solo podés crear inscripciones a tu nombre.");
            dto.setIdDescuento(null);
            dto.getDetallesInscripcion().forEach(detalle -> detalle.setCosto(null)); // se usa el costo del concepto
        }

        // Mapeo DTO a Entity
        Inscripcion inscripcion = inscripcionMapper.toEntity(dto);

        // setea alumno si encuentra un alumno con ese id
        inscripcion.setAlumno(alumnoRepo.findById(dto.getIdAlumno())
                .orElseThrow(() -> new NotFoundException("Alumno no encontrado. Id: " + dto.getIdAlumno())));

        // La secretaria se registra al cobrar (ms-facturas), no al crear: se ignora la del DTO
        inscripcion.setSecretaria(null);

        Integer costoMateria = obtenerCostoConcepto(TipoInscripcion.MATERIA);
        Integer costoExamen = obtenerCostoConcepto(TipoInscripcion.EXAMEN);

        for (int i = 0; i < dto.getDetallesInscripcion().size(); i++) {
            DetallesInscripcionDTO detalleDTO = dto.getDetallesInscripcion().get(i);
            DetallesInscripcion detalle = inscripcion.getDetalles().get(i);

            if (detalle instanceof DetalleMateria detalleMateria) {
                if (detalleDTO.getIdMateria() == null)
                    throw new BadRequestException("Un detalle tipo MATERIA requiere idMateria");
                detalleMateria.setMateria(
                        materiaRepo.findById(detalleDTO.getIdMateria())
                                .orElseThrow(() -> new NotFoundException(
                                        "No existe una materia con ese id: " + detalleDTO.getIdMateria())));
                Integer costoFinal = (detalleDTO.getCosto() != null) ? detalleDTO.getCosto() : costoMateria;
                if (costoFinal < 0)
                    throw new BadRequestException("El costo no puede ser negativo.");
                detalleMateria.setCosto(costoFinal);

            } else if (detalle instanceof DetalleExamen detalleExamen) {
                if (detalleDTO.getIdExamen() == null)
                    throw new BadRequestException("Un detalle tipo EXAMEN requiere idExamen.");
                detalleExamen.setExamen(examenRepo.findById(detalleDTO.getIdExamen())
                        .orElseThrow(() -> new NotFoundException(
                                "No existe un examen con ese id: " + detalleDTO.getIdExamen())));
                Integer costoFinal = (detalleDTO.getCosto() != null) ? detalleDTO.getCosto() : costoExamen;
                if (costoFinal < 0)
                    throw new BadRequestException("El costo no puede ser negativo.");
                detalleExamen.setCosto(costoFinal);
            } else // maneja el caso en que el detalle no sea ni materia ni examen
                throw new BadRequestException("Tipo de detalle desconocido.");
        }

        Descuento descuento = null;
        if (dto.getIdDescuento() != null)
            descuento = descuentoRepo.findById(dto.getIdDescuento())
                    .orElseThrow(
                            () -> new NotFoundException("No existe un descuento con ese id: " + dto.getIdDescuento()));

        inscripcion.setDescuento(descuento);

        inscripcion.setFechaInscripcion(LocalDate.now());
        inscripcion.setEstadoPago(EstadoPago.PENDIENTE);
        inscripcion.setTotal(calcularTotal(inscripcion.getDetalles(), descuento));

        log.debug("Total de inscripcion calculado: {}", inscripcion.getTotal());
        log.debug("Guardando nueva inscripcion en la base de datos.");

        return inscripcionMapper.toDto(inscripcionRepo.save(inscripcion));
    }

    /**
     * Actualiza una inscripción existente.
     * 
     * @param dto El DTO con los datos actualizados de la inscripción.
     * @return La inscripción actualizada.
     */
    @Transactional
    @CachePut(cacheNames = "inscripciones", key = "'id:'+ #id")
    public InscripcionDTO actualizarInscripcion(Integer id, InscripcionDTO dto) {
        log.debug("Iniciando actualizacion de inscripcion con ID: {}", id);

        // validar que haya detalles en el dto
        if (dto.getDetallesInscripcion() == null || dto.getDetallesInscripcion().isEmpty())
            throw new BadRequestException("La inscripcion debe tener al menos un detalle.");

        // obtener inscripcion existente
        Inscripcion inscripcionExistente = inscripcionRepo.findByIdInscripcionAndActivoTrue(id)
                .orElseThrow(() -> new NotFoundException("La inscripcion no existe."));

        if (inscripcionExistente.getEstadoPago() == EstadoPago.PAGADO)
            throw new BusinessException("No se puede modificar una inscripcion pagada.");

        Integer costoMateria = obtenerCostoConcepto(TipoInscripcion.MATERIA);
        Integer costoExamen = obtenerCostoConcepto(TipoInscripcion.EXAMEN);

        // Limpiamos los detalles actuales para reemplazarlos con los nuevos
        inscripcionExistente.getDetalles().clear();

        // Mapeamos los nuevos detalles usando el mapper
        Inscripcion inscripcionTemporal = inscripcionMapper.toEntity(dto);
        List<DetallesInscripcion> nuevosDetalles = inscripcionTemporal.getDetalles();

        for (int i = 0; i < dto.getDetallesInscripcion().size(); i++) {
            DetallesInscripcionDTO detalleDTO = dto.getDetallesInscripcion().get(i);
            DetallesInscripcion detalle = nuevosDetalles.get(i);

            if (detalle instanceof DetalleMateria detalleMateria) {
                if (detalleDTO.getIdMateria() == null)
                    throw new BadRequestException("Un detalle tipo MATERIA requiere idMateria");
                detalleMateria.setMateria(
                        materiaRepo.findById(detalleDTO.getIdMateria())
                                .orElseThrow(() -> new NotFoundException(
                                        "No existe una materia con ese id: " + detalleDTO.getIdMateria())));
                Integer costoFinal = (detalleDTO.getCosto() != null) ? detalleDTO.getCosto() : costoMateria;
                if (costoFinal < 0)
                    throw new BadRequestException("El costo no puede ser negativo.");
                detalleMateria.setCosto(costoFinal);
            } else if (detalle instanceof DetalleExamen detalleExamen) {
                if (detalleDTO.getIdExamen() == null)
                    throw new BadRequestException("Un detalle tipo EXAMEN requiere idExamen.");
                detalleExamen.setExamen(examenRepo.findById(detalleDTO.getIdExamen())
                        .orElseThrow(() -> new NotFoundException(
                                "No existe un examen con ese id: " + detalleDTO.getIdExamen())));
                Integer costoFinal = (detalleDTO.getCosto() != null) ? detalleDTO.getCosto() : costoExamen;
                if (costoFinal < 0)
                    throw new BadRequestException("El costo no puede ser negativo.");
                detalleExamen.setCosto(costoFinal);
            } else {
                throw new BadRequestException("Tipo de detalle desconocido.");
            }

            // Relacionamos con la inscripcion existente
            detalle.setInscripcion(inscripcionExistente);
            inscripcionExistente.getDetalles().add(detalle);
        }

        Descuento descuento = null;
        if (dto.getIdDescuento() != null)
            descuento = descuentoRepo.findById(dto.getIdDescuento())
                    .orElseThrow(
                            () -> new NotFoundException("No existe un descuento con ese id: " + dto.getIdDescuento()));

        inscripcionExistente.setDescuento(descuento);

        // Recalculamos el total
        inscripcionExistente.setTotal(calcularTotal(inscripcionExistente.getDetalles(), descuento));

        log.debug("Nuevo total de inscripcion calculado: {}", inscripcionExistente.getTotal());
        log.debug("Guardando inscripcion actualizada en la base de datos.");

        return inscripcionMapper.toDto(inscripcionRepo.save(inscripcionExistente));
    }

    /**
     * Obtiene una inscripción por su ID.
     * 
     * @param id El ID de la inscripción a obtener.
     * @return La inscripción encontrada.
     */
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "inscripciones", key = "'id:' + #id")
    public InscripcionDTO obtenerPorId(Integer id) {
        log.debug("Buscando inscripcion por ID: {}", id);
        Inscripcion inscripcion = inscripcionRepo.findByIdInscripcionAndActivoTrue(id)
                .orElseThrow(() -> new NotFoundException("Inscripcion no encontrada."));
        return inscripcionMapper.toDto(inscripcion);
    }

    /**
     * Lista todas las inscripciones con paginación.
     * 
     * @param nombre     Filtra por nombre del alumno (opcional).
     * @param estadoPago Filtra por estado de pago; null para todos.
     * @param pageable   La configuración de paginación.
     * @return Una página de inscripciones.
     */
    @Transactional(readOnly = true)
    public Page<InscripcionDTO> listarInscripciones(String nombre, EstadoPago estadoPago, Pageable pageable) {
        Collection<EstadoPago> estados = estadoPago != null ? EnumSet.of(estadoPago) : EnumSet.allOf(EstadoPago.class);
        Page<InscripcionDTO> pagina;
        if (usuarioActual.esSoloAlumno()) {
            // Un alumno solo ve sus propias inscripciones (se ignora el filtro por nombre)
            log.debug("Listando inscripciones del alumno con ID: {}", usuarioActual.id());
            pagina = inscripcionRepo.findByAlumno_IdUsuarioAndEstadoPagoInAndActivoTrue(usuarioActual.id(), estados, pageable)
                    .map(inscripcionMapper::toDto);
        } else if (nombre != null && !nombre.isBlank()) {
            log.debug("Listando inscripciones para alumnos con nombre que contenga: {}", nombre);
            pagina = inscripcionRepo.findByAlumnoNombreContainingIgnoreCaseAndEstadoPagoInAndActivoTrue(nombre, estados, pageable)
                    .map(inscripcionMapper::toDto);
        } else {
            log.debug("Listando inscripciones con paginacion");
            pagina = inscripcionRepo.findByEstadoPagoInAndActivoTrue(estados, pageable).map(inscripcionMapper::toDto);
        }
        pagina.getContent().forEach(this::cachearElemento);
        return pagina;
    }

    /**
     * Elimina una inscripción por su ID (borrado lógico).
     * 
     * @param id El ID de la inscripción a eliminar.
     */
    @Transactional
    @CacheEvict(cacheNames = "inscripciones", key = "'id:'+ #id")
    public void eliminarInscripcion(Integer id) {
        log.debug("Iniciando eliminacion logica de inscripcion con ID: {}", id);
        Inscripcion existente = inscripcionRepo.findByIdInscripcionAndActivoTrue(id)
                .orElseThrow(() -> new NotFoundException("Inscripcion no encontrada. Id: " + id));
        // Una inscripción pagada ya tiene factura asociada: no se puede dar de baja
        if (existente.getEstadoPago() == EstadoPago.PAGADO)
            throw new BusinessException("No se puede eliminar una inscripción pagada.");
        existente.setActivo(false);
        inscripcionRepo.save(existente);
    }

    // funciones auxiliares

    /**
     * Obtiene un concepto por su tipo.
     * 
     * @param tipoInscripcion El tipo de concepto a obtener.
     * @return El concepto encontrado.
     */
    private Integer obtenerCostoConcepto(TipoInscripcion tipoInscripcion) {
        String nombre = switch (tipoInscripcion) {
            case MATERIA -> "materia"; // o podria ser matricula, depende de como se llame en la bd
            case EXAMEN -> "examen";
        };
        Concepto concepto = conceptoRepo.findFirstByNombreIgnoreCaseAndActivoTrueOrderByIdConcepto(nombre)
                .orElseThrow(() -> new NotFoundException("No se encontró un concepto con el nombre: " + nombre));
        return concepto.getMontoBase();
    }

    /**
     * Calcula el monto total de una inscripción aplicando el descuento si existe.
     * 
     * @param detalles  Lista de detalles de la inscripción.
     * @param descuento Entidad de descuento (opcional).
     * @return El total final calculado.
     */
    private int calcularTotal(List<DetallesInscripcion> detalles, Descuento descuento) {
        int subtotal = detalles.stream()
                .mapToInt(DetallesInscripcion::getCosto)
                .sum();
        if (descuento != null && descuento.getPorcentaje() != null && descuento.getPorcentaje() > 0) {
            int montoDescuento = (subtotal * descuento.getPorcentaje()) / 100;
            return Math.max(0, subtotal - montoDescuento);
        }
        return subtotal;
    }


    /**
     * Cachea un elemento InscripcionDTO en la caché del dominio.
     *
     * @param dto El DTO de inscripción a cachear.
     */
    private void cachearElemento(InscripcionDTO dto) {
        Cache cache = cacheManager.getCache(DOMINIO);
        if (cache == null) {
            throw new IllegalStateException("No está configurada la caché del dominio " + DOMINIO);
        }
        cache.put("id:" + dto.getIdInscripcion(), dto);
    }

}
