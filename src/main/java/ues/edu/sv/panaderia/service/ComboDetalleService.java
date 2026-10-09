package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.ComboDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.ComboDetalleMapper;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ComboDetalleService {

    private final ComboDetalleRepository repository;
    private final ComboRepository comboRepository;
    private final ProductoRepository productoRepository;
    private final ComboDetalleMapper mapper;

    @Transactional
    public ComboDetalleResponse crear(
            ComboDetalleRequest request
    ) {

        Combo combo = comboRepository.findById(
                request.getComboId()
        ).orElseThrow(() -> new RuntimeException(
                "El combo no existe"
        ));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RuntimeException(
                "El producto no existe"
        ));

        ComboDetalle detalle = mapper.toEntity(
                request,
                combo,
                producto
        );

        detalle = repository.save(detalle);

        return mapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<ComboDetalleResponse> listar() {

        return repository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ComboDetalleResponse buscarPorId(
            Integer id
    ) {

        ComboDetalle detalle = repository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El detalle del combo no existe"
                ));

        return mapper.toResponse(detalle);
    }

    @Transactional(readOnly = true)
    public List<ComboDetalleResponse> listarPorCombo(
            Integer comboId
    ) {

        return repository.findByComboId(comboId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComboDetalleResponse> listarPorProducto(
            Integer productoId
    ) {

        return repository.findByProductoId(productoId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public ComboDetalleResponse actualizar(
            Integer id,
            ComboDetalleRequest request
    ) {

        ComboDetalle detalle = repository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El detalle del combo no existe"
                ));

        Combo combo = comboRepository.findById(
                request.getComboId()
        ).orElseThrow(() -> new RuntimeException(
                "El combo no existe"
        ));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RuntimeException(
                "El producto no existe"
        ));

        mapper.updateEntity(
                detalle,
                request,
                combo,
                producto
        );

        detalle = repository.save(detalle);

        return mapper.toResponse(detalle);
    }

    @Transactional
    public void eliminar(Integer id) {

        ComboDetalle detalle = repository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El detalle del combo no existe"
                ));

        repository.delete(detalle);
    }
}
