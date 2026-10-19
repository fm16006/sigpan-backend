package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import ues.edu.sv.panaderia.excepcion.ConflictoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.InventarioProductoMapper;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InventarioProductoService {

    private final InventarioProductoRepository inventarioRepository;
    private final ProductoRepository productoRepository;
    private final InventarioProductoMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final InventarioSucursalService inventarioSucursalService;

    @Transactional
    public InventarioProductoResponse crear(
            InventarioProductoRequest request
    ) throws JsonProcessingException {

        return crear(request, null);
    }

    /** Abre el inventario de un producto en una sucursal (la pedida, o la del usuario, o la principal). */
    @Transactional
    public InventarioProductoResponse crear(
            InventarioProductoRequest request,
            Integer usuarioId
    ) throws JsonProcessingException {

        if (request.getProductoId() == null) {
            throw new SolicitudInvalidaException("Debe indicar el producto");
        }

        if (request.getCantidadMinima() == null ||
                request.getCantidadMinima()
                        .compareTo(BigDecimal.ZERO) < 0) {

            throw new SolicitudInvalidaException("La cantidad mínima no puede ser negativa");
        }

        Sucursal sucursal = inventarioSucursalService.sucursalDe(request.getSucursalId(), usuarioId);

        if (inventarioRepository
                .findByProductoIdAndSucursalId(request.getProductoId(), sucursal.getId())
                .isPresent()) {

            throw new ConflictoException("El producto ya tiene un inventario en la sucursal "
                    + sucursal.getNombre());
        }

        Producto producto =
                productoRepository.findById(
                        request.getProductoId()
                ).orElseThrow(() ->
                        new RecursoNoEncontradoException("Producto no existe"));

        InventarioProducto inventario =
                mapper.toEntity(
                        request,
                        producto,
                        sucursal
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

    /** Inventarios de todas las sucursales, una fila por producto y sucursal. */
    @Transactional(readOnly = true)
    public List<InventarioProductoResponse> listar() {

        return inventarioRepository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    /**
     * Existencias de una sucursal (se abren en cero las que falten) o, con {@code sucursalId} null,
     * una fila por producto con la suma de todas las sucursales.
     */
    @Transactional
    public List<InventarioProductoResponse> listar(Integer sucursalId) {

        if (sucursalId == null) {
            Map<Integer, BigDecimal> totales = inventarioSucursalService.existenciasProductos(null);
            return productoRepository.findAll().stream()
                    .map(p -> mapper.toResponseTotal(p, totales.getOrDefault(p.getId(), BigDecimal.ZERO)))
                    .toList();
        }

        inventarioSucursalService.completar(inventarioSucursalService.validarSucursal(sucursalId));
        return inventarioRepository.findBySucursalId(sucursalId)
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
                                new RecursoNoEncontradoException("El inventario no existe"));

        return mapper.toResponse(inventario);
    }

    /** Inventario del producto en la sucursal (se abre en cero si falta), o la suma si es null. */
    @Transactional
    public InventarioProductoResponse buscarPorProducto(
            Integer productoId,
            Integer sucursalId
    ) {

        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no existe"));

        if (sucursalId == null) {
            return mapper.toResponseTotal(producto, inventarioRepository
                    .findByProductoIdOrderBySucursalIdAsc(productoId).stream()
                    .map(InventarioProducto::getCantidad)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
        }

        return mapper.toResponse(inventarioSucursalService.productoEn(
                producto, inventarioSucursalService.sucursal(sucursalId)));
    }

    @Transactional
    public InventarioProductoResponse actualizar(
            Integer id,
            InventarioProductoRequest request
    ) throws JsonProcessingException {

        InventarioProducto inventario =
                inventarioRepository.findById(id)
                        .orElseThrow(() ->
                                new RecursoNoEncontradoException("El inventario no existe"));

        if (request.getCantidadMinima() == null ||
                request.getCantidadMinima()
                        .compareTo(BigDecimal.ZERO) < 0) {

            throw new SolicitudInvalidaException("La cantidad mínima no puede ser negativa");
        }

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
                                new RecursoNoEncontradoException("El inventario no existe"));

        if (!inventario.getMovimientos().isEmpty() || inventario.getCantidad().signum() != 0) {
            throw new ConflictoException("No se puede eliminar un inventario con existencias o movimientos");
        }

        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(),
                "se elimino informacion de inventario del producto "+inventario.getProducto().getNombre()
                ,objectMapper.writeValueAsString(mapper.toResponse(inventario)));
        inventarioRepository.delete(inventario);
    }
}


