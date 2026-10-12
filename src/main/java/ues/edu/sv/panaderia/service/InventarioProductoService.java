package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.InventarioMateriaPrimaMapper;
import ues.edu.sv.panaderia.modelo.mapper.InventarioProductoMapper;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InventarioProductoService {

    private final InventarioProductoRepository inventarioRepository;
    private final ProductoRepository materiaPrimaRepository;
    private final InventarioProductoMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public InventarioProductoResponse crear(
            InventarioProductoRequest request
    ) throws JsonProcessingException {

        if (request.getProductoId() == null) {
            throw new RuntimeException(
                    "Debe indicar el producto"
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
                .findByProductoId(request.getProductoId())
                .isPresent()) {

            throw new RuntimeException(
                    "La materia prima ya tiene un inventario"
            );
        }

        Producto producto =
                materiaPrimaRepository.findById(
                        request.getProductoId()
                ).orElseThrow(() ->
                        new RuntimeException(
                                "Producto no existe"
                        ));

        InventarioProducto inventario =
                mapper.toEntity(
                        request,
                        producto
                );

        inventario.setCantidad(BigDecimal.ZERO);
        inventario.setFechaActualizacion(
                LocalDateTime.now()
        );

        inventario =
                inventarioRepository.save(inventario);

        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se creo registro para inventario de producto para "+inventario.getProducto().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(inventario)));
        return mapper.toResponse(inventario);
    }

    @Transactional(readOnly = true)
    public List<InventarioProductoResponse> listar() {

        return inventarioRepository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public InventarioProductoResponse buscarPorId(
            Integer id
    ) {

        InventarioProducto inventario =
                inventarioRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "El inventario no existe"
                                ));

        return mapper.toResponse(inventario);
    }

    @Transactional(readOnly = true)
    public InventarioProductoResponse buscarPorProducto(
            Integer productoId
    ) {

        InventarioProducto inventario =
                inventarioRepository.findByProductoId(
                        productoId
                ).orElseThrow(() ->
                        new RuntimeException(
                                "La materia prima no tiene inventario"
                        ));

        return mapper.toResponse(inventario);
    }

    @Transactional
    public InventarioProductoResponse actualizar(
            Integer id,
            InventarioProductoRequest request
    ) throws JsonProcessingException {

        InventarioProducto inventario =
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

        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se creo actualizo informacion de producto para "+inventario.getProducto().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(inventario)));
        return mapper.toResponse(inventario);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        InventarioProducto inventario =
                inventarioRepository.findById(id)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "El inventario no existe"
                                ));

        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se creo elimino informacion de materia prima para "+inventario.getProducto().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(inventario)));
        inventarioRepository.delete(inventario);
    }
}


