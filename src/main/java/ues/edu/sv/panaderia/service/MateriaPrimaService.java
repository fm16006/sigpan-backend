package ues.edu.sv.panaderia.service;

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

@Service
@RequiredArgsConstructor
public class MateriaPrimaService {

    private final MateriaPrimaRepository materiaPrimaRepository;
    private final MateriaPrimaMapper materiaPrimaMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public MateriaPrimaResponse crear(
            MateriaPrimaRequest request
    ) throws JsonProcessingException {

        MateriaPrima materiaPrima =
                materiaPrimaMapper.toEntity(request);

        materiaPrima =
                materiaPrimaRepository.save(materiaPrima);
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
                        .orElseThrow(() -> new RuntimeException(
                                "La materia prima no existe"
                        ));

        return materiaPrimaMapper.toResponse(materiaPrima);
    }

    @Transactional(readOnly = true)
    public List<MateriaPrimaResponse> listarStockBajo() {

        return materiaPrimaRepository
                .findAll()
                .stream()
                .filter(materiaPrima ->
                        materiaPrima.getActivo()
                                && materiaPrima.getInventario() != null
                                && materiaPrima.getInventario().getCantidad()
                                .compareTo(BigDecimal.valueOf(materiaPrima.getStockMinimo())) <= 0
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
                        .orElseThrow(() -> new RuntimeException(
                                "La materia prima no existe"
                        ));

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
                        .orElseThrow(() -> new RuntimeException(
                                "La materia prima no existe"
                        ));
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "se elimino una materia prima",objectMapper.writeValueAsString(materiaPrimaMapper.toResponse(materiaPrima)));
        materiaPrimaRepository.delete(materiaPrima);
    }
}
