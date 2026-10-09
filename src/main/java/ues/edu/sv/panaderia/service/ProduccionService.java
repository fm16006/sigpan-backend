package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Produccion;
import ues.edu.sv.panaderia.modelo.mapper.ProduccionMapper;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProduccionService {

    private final ProduccionRepository produccionRepository;
    private final ProductoRepository productoRepository;
    private final ProduccionMapper produccionMapper;

    @Transactional
    public ProduccionResponse crear(ProduccionRequest request) {

        if (request.getCantidad() == null ||
                request.getCantidad() <= 0) {

            throw new RuntimeException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() ->
                new RuntimeException(
                        "El producto no existe"
                ));

        Produccion produccion =
                produccionMapper.toEntity(
                        request,
                        producto
                );

        produccion =
                produccionRepository.save(produccion);

        return produccionMapper.toResponse(produccion);
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listar() {

        return produccionRepository.findAll()
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProduccionResponse buscarPorId(Integer id) {

        Produccion produccion =
                produccionRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "La producción no existe"
                                ));

        return produccionMapper.toResponse(produccion);
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listarPorProducto(
            Integer productoId
    ) {

        return produccionRepository
                .findByProductoId(productoId)
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listarPorEstado(
            String estado
    ) {

        return produccionRepository
                .findByEstado(estado)
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional
    public ProduccionResponse cambiarEstado(
            Integer id,
            String estado
    ) {

        Produccion produccion =
                produccionRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "La producción no existe"
                                ));

        produccion.setEstado(estado);

        produccion =
                produccionRepository.save(produccion);

        return produccionMapper.toResponse(produccion);
    }

    @Transactional
    public void eliminar(Integer id) {

        Produccion produccion =
                produccionRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "La producción no existe"
                                ));

        produccionRepository.delete(produccion);
    }
}
