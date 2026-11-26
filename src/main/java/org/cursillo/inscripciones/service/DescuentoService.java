package org.cursillo.inscripciones.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cursillo.commons.dto.DescuentoDTO;
import org.cursillo.commons.entities.descuentos.Descuento;
import org.cursillo.inscripciones.exception.BadRequestException;
import org.cursillo.inscripciones.exception.NotFoundException;
import org.cursillo.inscripciones.mapper.DescuentoMapper;
import org.cursillo.inscripciones.repository.DescuentoRepository;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DescuentoService {

    private final DescuentoRepository descuentoRepo;
    private final DescuentoMapper descuentoMapper;

    private final CacheManager cacheManager;
    private static final String DOMINIO = "descuentos";

    // Límites de la tabla: nombre varchar(50), descripcion varchar(100)
    private static final int LARGO_MAXIMO_NOMBRE = 50;
    private static final int LARGO_MAXIMO_DESCRIPCION = 100;

    /**
     * Crea un nuevo descuento.
     * 
     * @param dto El DTO con los datos del descuento.
     * @return El descuento creado.
     */
    @Transactional
    @CachePut(cacheNames = "descuentos", key = "'id:' + #result.idDescuento")
    public DescuentoDTO crearDescuento(DescuentoDTO dto) {
        validarDescuento(dto, 0);
        log.debug("Creando descuento...");
        Descuento descuento = descuentoMapper.toEntity(dto);
        return descuentoMapper.toDto(descuentoRepo.save(descuento));
    }

    /**
     * Actualiza un descuento existente.
     * 
     * @param id  El ID del descuento a actualizar.
     * @param dto El DTO con los datos actualizados del descuento.
     * @return El descuento actualizado.
     */
    @Transactional
    @CachePut(cacheNames = "descuentos", key = "'id:' + #id")
    public DescuentoDTO actualizarDescuento(Integer id, DescuentoDTO dto) {
        log.debug("Actualizando descuento con id: {}", id);
        Descuento descuento = descuentoRepo.findByIdDescuentoAndActivoTrue(id)
                .orElseThrow(() -> new NotFoundException("Descuento no encontrado"));

        // Se valida igual que al crear: sin esto se podía guardar un porcentaje de 300 o un nombre vacío
        validarDescuento(dto, id);
        descuento.setNombre(dto.getNombre());
        descuento.setPorcentaje(dto.getPorcentaje());
        descuento.setDescripcion(dto.getDescripcion());

        return descuentoMapper.toDto(descuentoRepo.save(descuento));
    }

    /**
     * Obtiene un descuento por su ID.
     * 
     * @param id El ID del descuento a obtener.
     * @return El descuento obtenido.
     */
    @Transactional
    @Cacheable(cacheNames = "descuentos", key = "'id:'+ #id")
    public DescuentoDTO obtenerDescuentoPorId(Integer id) {
        log.debug("Obteniendo descuento con id: {}", id);
        Descuento descuento = descuentoRepo.findByIdDescuentoAndActivoTrue(id)
                .orElseThrow(() -> new NotFoundException("Descuento no encontrado."));
        return descuentoMapper.toDto(descuento);
    }

    /**
     * Lista los descuentos activos con paginacion.
     * 
     * @param pageable El objeto Pageable con la informacion de paginacion.
     * @return Un Page de DescuentoDTO con los descuentos activos.
     */
    @Transactional(readOnly = true)
    public Page<DescuentoDTO> listarDescuentos(String nombreDescuento, Pageable pageable) {
        Page<DescuentoDTO> pagina;

        if (nombreDescuento == null || nombreDescuento.isBlank()) {
            log.debug("Listando todos los descuentos con paginacion...");
            pagina = descuentoRepo.findByActivoTrue(pageable)
                    .map(descuentoMapper::toDto);
        } else {
            pagina = buscarPorNombre(nombreDescuento, pageable);
        }

        pagina.getContent().forEach(this::cachearElemento);
        return pagina;
    }

    /**
     * Elimina un descuento por su ID (borrado logico).
     * 
     * @param id El ID del descuento a eliminar.
     */
    @Transactional
    @CacheEvict(cacheNames = "descuentos", key = "'id:' + #id")
    public void eliminarDescuento(Integer id) {
        log.debug("Eliminando descuento con id: {}", id);
        Descuento descuento = descuentoRepo.findByIdDescuentoAndActivoTrue(id)
                .orElseThrow(() -> new NotFoundException("Descuento no encontrado"));

        descuento.setActivo(false);
        descuentoRepo.save(descuento);
    }

    // funciones auxiliares

    private Page<DescuentoDTO> buscarPorNombre(String nombreDescuento, Pageable pageable) {
        log.debug("Buscando descuentos por nombre: {}", nombreDescuento);
        return descuentoRepo.findByNombreContainingIgnoreCaseAndActivoTrue(nombreDescuento, pageable)
                .map(descuentoMapper::toDto);
    }

    /**
     * Normaliza el DTO (recorta nombre y descripción; descripción vacía = null) y lo valida.
     *
     * @param excluir descuento que se está editando (no choca consigo mismo); 0 al crear
     */
    private void validarDescuento(DescuentoDTO dto, Integer excluir) {
        String nombre = dto.getNombre() == null ? "" : dto.getNombre().trim();
        String descripcion = dto.getDescripcion() == null ? "" : dto.getDescripcion().trim();
        dto.setNombre(nombre);
        dto.setDescripcion(descripcion.isEmpty() ? null : descripcion);

        if (nombre.isEmpty()) {
            throw new BadRequestException("El nombre del descuento es obligatorio.");
        }
        if (nombre.length() > LARGO_MAXIMO_NOMBRE) {
            throw new BadRequestException("El nombre no puede tener más de " + LARGO_MAXIMO_NOMBRE + " caracteres.");
        }
        if (descripcion.length() > LARGO_MAXIMO_DESCRIPCION) {
            throw new BadRequestException("La descripción no puede tener más de " + LARGO_MAXIMO_DESCRIPCION + " caracteres.");
        }
        if (dto.getPorcentaje() == null || dto.getPorcentaje() < 1 || dto.getPorcentaje() > 100) {
            throw new BadRequestException("El porcentaje debe ser un número entre 1 y 100.");
        }
        if (descuentoRepo.existeNombre(nombre, excluir)) {
            throw new BadRequestException("Ya existe un descuento con ese nombre.");
        }
    }

    private void cachearElemento(DescuentoDTO dto) {
        Cache cache = cacheManager.getCache(DOMINIO);

        if (cache == null) {
            throw new IllegalStateException("No está configurada la caché del dominio " + DOMINIO);
        }

        cache.put("id:" + dto.getIdDescuento(), dto);
    }
}