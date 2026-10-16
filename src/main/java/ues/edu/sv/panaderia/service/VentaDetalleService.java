package ues.edu.sv.panaderia.service;


import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VentaDetalleService {

    private final VentaDetalleRepository detalleRepository;
    private final VentaDetalleMapper detalleMapper;

    @Transactional(readOnly = true)
    public List<VentaDetalleResponse> listar() {

        return detalleRepository.findAll()
                .stream()
                .map(detalleMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VentaDetalleResponse buscarPorId(Integer id) {

        VentaDetalle detalle = detalleRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNoEncontradoException("El detalle no existe"));

        return detalleMapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<VentaDetalleResponse> listarPorVenta(
            Integer ventaId
    ) {

        return detalleRepository.findByVentaId(ventaId)
                .stream()
                .map(detalleMapper::toResponse)
                .toList();
    }
}
