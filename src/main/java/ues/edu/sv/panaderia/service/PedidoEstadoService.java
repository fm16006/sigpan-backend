package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.response.PedidoEstadoResponse;
import ues.edu.sv.panaderia.modelo.entity.PedidoEstado;
import ues.edu.sv.panaderia.modelo.mapper.PedidoEstadoMapper;
import ues.edu.sv.panaderia.repository.PedidoEstadoRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PedidoEstadoService {

    private final PedidoEstadoRepository repository;
    private final PedidoEstadoMapper mapper;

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
                        new RecursoNoEncontradoException("El estado no existe"));

        return mapper.toResponse(estado);
    }

    @Transactional(readOnly = true)
    public List<PedidoEstadoResponse> listarPorVenta(
            Integer ventaId
    ) {

        return repository
                .findByVentaIdOrderByFechaAscIdAsc(ventaId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }
}
