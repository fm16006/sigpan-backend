package ues.edu.sv.panaderia.service;


import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.mapper.MateriaPrimaMapper;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MateriaPrimaService {

    private final MateriaPrimaRepository materiaPrimaRepository;
    private final MateriaPrimaMapper materiaPrimaMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final InventarioSucursalService inventarioSucursalService;

    @Transactional
    public MateriaPrimaResponse crear(
            MateriaPrimaRequest request
    ) throws JsonProcessingException {

        MateriaPrima materiaPrima =
                materiaPrimaMapper.toEntity(request);

        materiaPrima =
                materiaPrimaRepository.save(materiaPrima);
        inventarioSucursalService.abrirInventarios(materiaPrima);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(), "se creo un nuevo registro de materia prima",objectMapper.writeValueAsString(materiaPrimaMapper.toResponse(materiaPrima)));
        return materiaPrimaMapper.toResponse(materiaPrima);
    }

    @Transactional(readOnly = true)
    public List<MateriaPrimaResponse> listar() {

        return materiaPrimaRepository.findAll()
                .stream()
                .map(materiaPrimaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MateriaPrimaResponse> listarActivas() {

        return materiaPrimaRepository.findByActivoTrue()
                .stream()
                .map(materiaPrimaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public MateriaPrimaResponse buscarPorId(
            Integer id
    ) {

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));

        return materiaPrimaMapper.toResponse(materiaPrima);
    }

    /** Materias primas activas en o bajo su minimo, segun la existencia de la sucursal de la tienda en linea. */
    @Transactional
    public List<MateriaPrimaResponse> listarStockBajo() {

        return listarStockBajo(inventarioSucursalService.sucursalEnLinea().getId());
    }

    /**
     * Materias primas activas en o bajo su minimo en una sucursal; con {@code sucursalId} null, segun la suma
     * de todas. Solo cuenta las que tienen inventario abierto ahi.
     */
    @Transactional
    public List<MateriaPrimaResponse> listarStockBajo(Integer sucursalId) {

        inventarioSucursalService.completar(sucursalId);
        Map<Integer, BigDecimal> existencias = inventarioSucursalService.existenciasMaterias(sucursalId);

        return materiaPrimaRepository
                .findAll()
                .stream()
                .filter(materiaPrima ->
                        materiaPrima.getActivo()
                                && existencias.containsKey(materiaPrima.getId())
                                && existencias.get(materiaPrima.getId())
                                .compareTo(materiaPrima.getStockMinimo()) <= 0
                )
                .map(materiaPrimaMapper::toResponse)
                .toList();
    }


    @Transactional
    public MateriaPrimaResponse actualizar(
            Integer id,
            MateriaPrimaRequest request
    ) throws JsonProcessingException {

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));

        materiaPrimaMapper.updateEntity(
                materiaPrima,
                request
        );

        materiaPrima =
                materiaPrimaRepository.save(materiaPrima);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "se actualizo una materia prima",objectMapper.writeValueAsString(materiaPrimaMapper.toResponse(materiaPrima)));
        return materiaPrimaMapper.toResponse(materiaPrima);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));
        materiaPrima.setActivo(false);
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "se desactivo una materia prima",objectMapper.writeValueAsString(materiaPrimaMapper.toResponse(materiaPrima)));
    }
}
