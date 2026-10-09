package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.PedidoEstadoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PedidoEstadoResponse;
import ues.edu.sv.panaderia.modelo.entity.PedidoEstado;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.mapper.PedidoEstadoMapper;
import ues.edu.sv.panaderia.repository.PedidoEstadoRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PedidoEstadoService {

    private final PedidoEstadoRepository repository;
    private final VentaRepository ventaRepository;
    private final PedidoEstadoMapper mapper;

    @Transactional
    public PedidoEstadoResponse crear(
            PedidoEstadoRequest request
    ) {

        Venta venta = ventaRepository.findById(
                request.getVentaId()
        ).orElseThrow(() ->
                new RuntimeException(
                        "La venta no existe"));

        PedidoEstado estado = mapper.toEntity(
                request,
                venta
        );

        estado = repository.save(estado);

        // Actualizamos el estado actual de la venta
        venta.setEstado(request.getEstado());

        ventaRepository.save(venta);

        return mapper.toResponse(estado);
    }

    @Transactional(readOnly = true)
    public List<PedidoEstadoResponse> listar() {

        return repository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PedidoEstadoResponse buscarPorId(
            Integer id
    ) {

        PedidoEstado estado = repository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "El estado no existe"));

        return mapper.toResponse(estado);
    }

    @Transactional(readOnly = true)
    public List<PedidoEstadoResponse> listarPorVenta(
            Integer ventaId
    ) {

        return repository
                .findByVentaIdOrderByFechaAsc(ventaId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public void eliminar(Integer id) {

        PedidoEstado estado = repository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "El estado no existe"));

        repository.delete(estado);
    }
}
