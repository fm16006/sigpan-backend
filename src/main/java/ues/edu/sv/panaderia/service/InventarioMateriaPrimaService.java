package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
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

    @Transactional
    public InventarioMateriaPrimaResponse crear(
            InventarioMateriaPrimaRequest request
    ) {

        if (request.getMateriaPrimaId() == null) {
            throw new RuntimeException(
                    "Debe indicar la materia prima"
            );
        }

        if (request.getCantidadMinima() == null ||
                request.getCantidadMinima()
                        .compareTo(BigDecimal.ZERO) < 0) {

            throw new RuntimeException(
                    "La cantidad mínima no puede ser negativa"
            );
        }

        if (inventarioRepository
                .findByMateriaPrimaId(request.getMateriaPrimaId())
                .isPresent()) {

            throw new RuntimeException(
                    "La materia prima ya tiene un inventario"
            );
        }

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(
                        request.getMateriaPrimaId()
                ).orElseThrow(() ->
                        new RuntimeException(
                                "La materia prima no existe"
                        ));

        InventarioMateriaPrima inventario =
                mapper.toEntity(
                        request,
                        materiaPrima
                );

        inventario.setCantidad(BigDecimal.ZERO);
        inventario.setFechaActualizacion(
                LocalDateTime.now()
        );

        inventario =
                inventarioRepository.save(inventario);

        return mapper.toResponse(inventario);
    }

    @Transactional(readOnly = true)
    public List<InventarioMateriaPrimaResponse> listar() {

        return inventarioRepository.findAll()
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
                                new RuntimeException(
                                        "El inventario no existe"
                                ));

        return mapper.toResponse(inventario);
    }

    @Transactional(readOnly = true)
    public InventarioMateriaPrimaResponse buscarPorMateriaPrima(
            Integer materiaPrimaId
    ) {

        InventarioMateriaPrima inventario =
                inventarioRepository.findByMateriaPrimaId(
                        materiaPrimaId
                ).orElseThrow(() ->
                        new RuntimeException(
                                "La materia prima no tiene inventario"
                        ));

        return mapper.toResponse(inventario);
    }

    @Transactional
    public InventarioMateriaPrimaResponse actualizar(
            Integer id,
            InventarioMateriaPrimaRequest request
    ) {

        InventarioMateriaPrima inventario =
                inventarioRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "El inventario no existe"
                                ));

        if (request.getCantidadMinima() == null ||
                request.getCantidadMinima()
                        .compareTo(BigDecimal.ZERO) < 0) {

            throw new RuntimeException(
                    "La cantidad mínima no puede ser negativa"
            );
        }

        inventario.setCantidadMinima(
                request.getCantidadMinima()
        );

        inventario.setFechaActualizacion(
                LocalDateTime.now()
        );

        inventario =
                inventarioRepository.save(inventario);

        return mapper.toResponse(inventario);
    }

    @Transactional
    public void eliminar(Integer id) {

        InventarioMateriaPrima inventario =
                inventarioRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "El inventario no existe"
                                ));

        inventarioRepository.delete(inventario);
    }
}


