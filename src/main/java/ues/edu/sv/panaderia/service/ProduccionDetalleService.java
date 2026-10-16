package ues.edu.sv.panaderia.service;


import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.ProduccionDetalle;
import ues.edu.sv.panaderia.modelo.mapper.ProduccionDetalleMapper;
import ues.edu.sv.panaderia.repository.ProduccionDetalleRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProduccionDetalleService {

    private final ProduccionDetalleRepository detalleRepository;
    private final ProduccionDetalleMapper detalleMapper;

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
                                new RecursoNoEncontradoException("El detalle de producción no existe"));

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
}
