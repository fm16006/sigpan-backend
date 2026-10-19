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
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InventarioMateriaPrimaService {

    private final InventarioMateriaPrimaRepository inventarioRepository;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final InventarioMateriaPrimaMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final InventarioSucursalService inventarioSucursalService;

    @Transactional
    public InventarioMateriaPrimaResponse crear(
            InventarioMateriaPrimaRequest request
    ) throws JsonProcessingException {

        return crear(request, null);
    }

    /** Abre el inventario de una materia prima en una sucursal (la pedida, o la del usuario, o la principal). */
    @Transactional
    public InventarioMateriaPrimaResponse crear(
            InventarioMateriaPrimaRequest request,
            Integer usuarioId
    ) throws JsonProcessingException {

        if (request.getMateriaPrimaId() == null) {
            throw new SolicitudInvalidaException("Debe indicar la materia prima");
        }

        if (request.getCantidadMinima() == null ||
                request.getCantidadMinima()
                        .compareTo(BigDecimal.ZERO) < 0) {

            throw new SolicitudInvalidaException("La cantidad mínima no puede ser negativa");
        }

        Sucursal sucursal = inventarioSucursalService.sucursalDe(request.getSucursalId(), usuarioId);

        if (inventarioRepository
                .findByMateriaPrimaIdAndSucursalId(request.getMateriaPrimaId(), sucursal.getId())
                .isPresent()) {

            throw new ConflictoException("La materia prima ya tiene un inventario en la sucursal "
                    + sucursal.getNombre());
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

    /** Inventarios de todas las sucursales, una fila por materia prima y sucursal. */
    @Transactional(readOnly = true)
    public List<InventarioMateriaPrimaResponse> listar() {

        return inventarioRepository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    /**
     * Existencias de una sucursal (se abren en cero las que falten) o, con {@code sucursalId} null,
     * una fila por materia prima con la suma de todas las sucursales.
     */
    @Transactional
    public List<InventarioMateriaPrimaResponse> listar(Integer sucursalId) {

        if (sucursalId == null) {
            Map<Integer, BigDecimal> totales = inventarioSucursalService.existenciasMaterias(null);
            return materiaPrimaRepository.findAll().stream()
                    .map(m -> mapper.toResponseTotal(m, totales.getOrDefault(m.getId(), BigDecimal.ZERO)))
                    .toList();
        }

        inventarioSucursalService.completar(inventarioSucursalService.validarSucursal(sucursalId));
        return inventarioRepository.findBySucursalId(sucursalId)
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

    /** Inventario de la materia prima en la sucursal (se abre en cero si falta), o la suma si es null. */
    @Transactional
    public InventarioMateriaPrimaResponse buscarPorMateriaPrima(
            Integer materiaPrimaId,
            Integer sucursalId
    ) {

        MateriaPrima materia = materiaPrimaRepository.findById(materiaPrimaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));

        if (sucursalId == null) {
            return mapper.toResponseTotal(materia, inventarioRepository
                    .findByMateriaPrimaIdOrderBySucursalIdAsc(materiaPrimaId).stream()
                    .map(InventarioMateriaPrima::getCantidad)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
        }

        return mapper.toResponse(inventarioSucursalService.materiaEn(
                materia, inventarioSucursalService.sucursal(sucursalId)));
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


