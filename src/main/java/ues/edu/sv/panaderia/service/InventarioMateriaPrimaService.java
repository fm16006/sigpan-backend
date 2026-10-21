package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import ues.edu.sv.panaderia.excepcion.ConflictoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.InventarioMateriaPrimaMapper;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InventarioMateriaPrimaService {

    private final InventarioMateriaPrimaRepository inventarioRepository;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final InventarioMateriaPrimaMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final InventarioSucursalService inventarioSucursalService;

    /** Abre el inventario del articulo (en la sucursal principal, la unica en operacion). */
    @Transactional
    public InventarioMateriaPrimaResponse crear(
            InventarioMateriaPrimaRequest request
    ) throws JsonProcessingException {

        if (request.getMateriaPrimaId() == null) {
            throw new SolicitudInvalidaException("Debe indicar la materia prima");
        }

        if (request.getCantidadMinima() == null ||
                request.getCantidadMinima()
                        .compareTo(BigDecimal.ZERO) < 0) {

            throw new SolicitudInvalidaException("La cantidad mínima no puede ser negativa");
        }

        Sucursal sucursal = inventarioSucursalService.principal();

        if (inventarioRepository
                .findByMateriaPrimaIdAndSucursalId(request.getMateriaPrimaId(), sucursal.getId())
                .isPresent()) {

            throw new ConflictoException("La materia prima ya tiene un inventario.");
        }

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(
                        request.getMateriaPrimaId()
                ).orElseThrow(() ->
                        new RecursoNoEncontradoException("La materia prima no existe"));

        InventarioMateriaPrima inventario =
                mapper.toEntity(
                        request,
                        materiaPrima,
                        sucursal
                );

        inventario.setCantidad(BigDecimal.ZERO);
        inventario.setFechaActualizacion(
                LocalDateTime.now()
        );

        inventario =
                inventarioRepository.save(inventario);

        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se creo registro para inventario de materia prima para "+inventario.getMateriaPrima().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(inventario)));
        return mapper.toResponse(inventario);
    }

    /** Existencias de todos los articulos (se abren en cero las que falten). */
    @Transactional
    public List<InventarioMateriaPrimaResponse> listar() {

        return inventarioRepository.findBySucursalId(inventarioSucursalService.completar())
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public InventarioMateriaPrimaResponse buscarPorId(
            Integer id
    ) {

        InventarioMateriaPrima inventario =
                inventarioRepository.findById(id)
                        .orElseThrow(() ->
                                new RecursoNoEncontradoException("El inventario no existe"));

        return mapper.toResponse(inventario);
    }

    /** Inventario del articulo (se abre en cero si falta). */
    @Transactional
    public InventarioMateriaPrimaResponse buscarPorMateriaPrima(
            Integer materiaPrimaId
    ) {

        MateriaPrima materia = materiaPrimaRepository.findById(materiaPrimaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));

        return mapper.toResponse(inventarioSucursalService.materiaEn(materia));
    }

    @Transactional
    public InventarioMateriaPrimaResponse actualizar(
            Integer id,
            InventarioMateriaPrimaRequest request
    ) throws JsonProcessingException {

        InventarioMateriaPrima inventario =
                inventarioRepository.findById(id)
                        .orElseThrow(() ->
                                new RecursoNoEncontradoException("El inventario no existe"));

        if (request.getCantidadMinima() == null ||
                request.getCantidadMinima()
                        .compareTo(BigDecimal.ZERO) < 0) {

            throw new SolicitudInvalidaException("La cantidad mínima no puede ser negativa");
        }


        inventario.setFechaActualizacion(
                LocalDateTime.now()
        );

        inventario =
                inventarioRepository.save(inventario);

        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se creo actualizo informacion de materia prima para "+inventario.getMateriaPrima().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(inventario)));
        return mapper.toResponse(inventario);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        InventarioMateriaPrima inventario =
                inventarioRepository.findById(id)
                        .orElseThrow(() ->
                                new RecursoNoEncontradoException("El inventario no existe"));

        if (!inventario.getMovimientos().isEmpty() || inventario.getCantidad().signum() != 0) {
            throw new ConflictoException("No se puede eliminar un inventario con existencias o movimientos");
        }

        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),
                "se elimino informacion de materia prima para "+inventario.getMateriaPrima().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(inventario)));
        inventarioRepository.delete(inventario);
    }
}


