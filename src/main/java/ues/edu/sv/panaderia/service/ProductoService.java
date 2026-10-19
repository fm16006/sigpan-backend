package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.ProductoMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final InventarioProductoRepository inventarioProductoRepository;
    private final ProductoMapper productoMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ProductoResponse crear(ProductoRequest request) throws JsonProcessingException {

        request.setCodigo(normalizarCodigo(request.getCodigo()));
        if (productoRepository.existsByCodigo(request.getCodigo())) {
            throw new ConflictoException("Ya existe un producto con el código " + request.getCodigo());
        }

        Categoria categoria = categoriaRepository.findById(request.getCategoriaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría no existe"));

        Producto producto = productoMapper.toEntity(request, categoria);

        producto = productoRepository.save(producto);
        inventarioProductoRepository.save(InventarioProducto.builder()
                .producto(producto)
                .build());
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(), "Se creo un nuevo producto", objectMapper.writeValueAsString(productoMapper.toResponse(producto)));
        return productoMapper.toResponse(producto);
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listar() {

        return productoRepository.findAll()
                .stream()
                .map(productoMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductoResponse buscarPorId(Integer id) {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        Optional<InventarioProducto> inv = inventarioProductoRepository.findByProductoId(producto.getId());
        if (inv.isPresent()) {

            return productoMapper.toResponse(producto, inv.get());
        } else {
            return productoMapper.toResponse(producto);

        }
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarPorCategoria(Integer categoriaId) {

        return productoRepository.findByCategoriaId(categoriaId)
                .stream()
                .map(productoMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarActivos() {

        return productoRepository.findByActivoTrue()
                .stream()
                .map(productoMapper::toResponse)
                .toList();
    }

    @Transactional
    public ProductoResponse actualizar(
            Integer id,
            ProductoRequest request,
            boolean puedeCambiarPrecio
    ) throws JsonProcessingException {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));

        request.setCodigo(normalizarCodigo(request.getCodigo()));
        if (productoRepository.existsByCodigoAndIdNot(request.getCodigo(), id)) {
            throw new ConflictoException("Ya existe un producto con el código " + request.getCodigo());
        }

        if (!puedeCambiarPrecio && request.getPrecio() != null
                && request.getPrecio().compareTo(producto.getPrecio()) != 0) {
            throw new AccesoDenegadoException("Solo el administrador puede cambiar el precio.");
        }

        Categoria categoria = categoriaRepository.findById(request.getCategoriaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La categoría no existe"));

        BigDecimal precioAnterior = producto.getPrecio();

        productoMapper.updateEntity(
                producto,
                request,
                categoria
        );

        producto = productoRepository.save(producto);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(), "Se actualizo un  producto", objectMapper.writeValueAsString(productoMapper.toResponse(producto)));
        if (precioCambio(precioAnterior, producto.getPrecio())) {
            logService.registrarCambio(TipoEvento.CAMBIO_PRECIO.name(),
                    "Se cambio el precio del producto " + producto.getNombre(),
                    precioAnterior, producto.getPrecio());
        }
        return productoMapper.toResponse(producto);
    }

    @Transactional
    public void eliminar(Integer id) throws JsonProcessingException {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));
        producto.setActivo(false);
        logService.guardar(TipoEvento.ELIMINAR_INFORMACION.name(), "Se desactivo un producto", objectMapper.writeValueAsString(productoMapper.toResponse(producto)));
    }

    private static boolean precioCambio(BigDecimal anterior, BigDecimal nuevo) {

        if (anterior == null || nuevo == null) {
            return anterior != nuevo;
        }
        return anterior.compareTo(nuevo) != 0;
    }

    private static String normalizarCodigo(String codigo) {
        return codigo == null ? null : codigo.trim().toUpperCase(Locale.ROOT);
    }
}
