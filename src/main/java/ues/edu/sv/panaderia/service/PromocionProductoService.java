package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Promocion;
import ues.edu.sv.panaderia.modelo.entity.PromocionProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.PromocionProductoMapper;
import ues.edu.sv.panaderia.repository.PromocionProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PromocionProductoService {

    private final PromocionProductoRepository repository;
    private final PromocionRepository promocionRepository;
    private final ProductoRepository productoRepository;
    private final PromocionProductoMapper mapper;

    @Transactional
    public PromocionProductoResponse crear(
            PromocionProductoRequest request
    ) {

        Promocion promocion = promocionRepository.findById(
                request.getPromocionId()
        ).orElseThrow(() -> new RuntimeException(
                "La promoción no existe"
        ));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RuntimeException(
                "El producto no existe"
        ));

        PromocionProducto promocionProducto =
                mapper.toEntity(
                        request,
                        promocion,
                        producto
                );

        promocionProducto = repository.save(
                promocionProducto
        );

        return mapper.toResponse(promocionProducto);
    }

    @Transactional(readOnly = true)
    public List<PromocionProductoResponse> listar() {

        return repository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromocionProductoResponse buscarPorId(
            Integer id
    ) {

        PromocionProducto promocionProducto =
                repository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "La relación promoción-producto no existe"
                        ));

        return mapper.toResponse(promocionProducto);
    }

    @Transactional(readOnly = true)
    public List<PromocionProductoResponse> listarPorPromocion(
            Integer promocionId
    ) {

        return repository.findByPromocionId(promocionId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PromocionProductoResponse> listarPorProducto(
            Integer productoId
    ) {

        return repository.findByProductoId(productoId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public PromocionProductoResponse actualizar(
            Integer id,
            PromocionProductoRequest request
    ) {

        PromocionProducto promocionProducto =
                repository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "La relación promoción-producto no existe"
                        ));

        Promocion promocion = promocionRepository.findById(
                request.getPromocionId()
        ).orElseThrow(() -> new RuntimeException(
                "La promoción no existe"
        ));

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() -> new RuntimeException(
                "El producto no existe"
        ));

        mapper.updateEntity(
                promocionProducto,
                request,
                promocion,
                producto
        );

        promocionProducto = repository.save(
                promocionProducto
        );

        return mapper.toResponse(promocionProducto);
    }

    @Transactional
    public void eliminar(Integer id) {

        PromocionProducto promocionProducto =
                repository.findById(id)
                        .orElseThrow(() -> new RuntimeException(
                                "La relación promoción-producto no existe"
                        ));

        repository.delete(promocionProducto);
    }
}

