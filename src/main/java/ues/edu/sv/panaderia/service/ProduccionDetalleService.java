package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Produccion;
import ues.edu.sv.panaderia.modelo.entity.ProduccionDetalle;
import ues.edu.sv.panaderia.modelo.mapper.ProduccionDetalleMapper;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.ProduccionDetalleRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProduccionDetalleService {

    private final ProduccionDetalleRepository detalleRepository;
    private final ProduccionRepository produccionRepository;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final ProduccionDetalleMapper detalleMapper;

    @Transactional
    public ProduccionDetalleResponse crear(
            ProduccionDetalleRequest request
    ) {

        if (request.getCantidad() == null ||
                request.getCantidad().compareTo(BigDecimal.ZERO) <= 0) {

            throw new RuntimeException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        Produccion produccion =
                produccionRepository.findById(
                        request.getProduccionId()
                ).orElseThrow(() ->
                        new RuntimeException(
                                "La producción no existe"
                        ));

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(
                        request.getMateriaPrimaId()
                ).orElseThrow(() ->
                        new RuntimeException(
                                "La materia prima no existe"
                        ));

        ProduccionDetalle detalle =
                detalleMapper.toEntity(
                        request,
                        produccion,
                        materiaPrima
                );

        detalle =
                detalleRepository.save(detalle);

        return detalleMapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<ProduccionDetalleResponse> listar() {

        return detalleRepository.findAll()
                .stream()
                .map(detalleMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProduccionDetalleResponse buscarPorId(
            Integer id
    ) {

        ProduccionDetalle detalle =
                detalleRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "El detalle de producción no existe"
                                ));

        return detalleMapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<ProduccionDetalleResponse> listarPorProduccion(
            Integer produccionId
    ) {

        return detalleRepository
                .findByProduccionId(produccionId)
                .stream()
                .map(detalleMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProduccionDetalleResponse> listarPorMateriaPrima(
            Integer materiaPrimaId
    ) {

        return detalleRepository
                .findByMateriaPrimaId(materiaPrimaId)
                .stream()
                .map(detalleMapper::toResponse)
                .toList();
    }

    @Transactional
    public ProduccionDetalleResponse actualizar(
            Integer id,
            ProduccionDetalleRequest request
    ) {

        if (request.getCantidad() == null ||
                request.getCantidad().compareTo(BigDecimal.ZERO) <= 0) {

            throw new RuntimeException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        ProduccionDetalle detalle =
                detalleRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "El detalle de producción no existe"
                                ));

        MateriaPrima materiaPrima =
                materiaPrimaRepository.findById(
                        request.getMateriaPrimaId()
                ).orElseThrow(() ->
                        new RuntimeException(
                                "La materia prima no existe"
                        ));

        detalle.setMateriaPrima(materiaPrima);
        detalle.setCantidad(request.getCantidad());

        detalle =
                detalleRepository.save(detalle);

        return detalleMapper.toResponse(detalle);
    }

    @Transactional
    public void eliminar(Integer id) {

        ProduccionDetalle detalle =
                detalleRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "El detalle de producción no existe"
                                ));

        detalleRepository.delete(detalle);
    }
}
