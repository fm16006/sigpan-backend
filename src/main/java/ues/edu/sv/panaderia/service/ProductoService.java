package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.ProductoMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProductoMapper productoMapper;

    @Transactional
    public ProductoResponse crear(ProductoRequest request) {

        Categoria categoria = categoriaRepository.findById(request.getCategoriaId())
                .orElseThrow(() -> new RuntimeException(
                        "La categoría no existe"
                ));

        Producto producto = productoMapper.toEntity(request, categoria);

        producto = productoRepository.save(producto);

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
                .orElseThrow(() -> new RuntimeException(
                        "El producto no existe"
                ));

        return productoMapper.toResponse(producto);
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
    ) {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El producto no existe"
                ));

        if (!puedeCambiarPrecio && request.getPrecio() != null
                && request.getPrecio().compareTo(producto.getPrecio()) != 0) {
            throw new AccesoDenegadoException("Solo el administrador puede cambiar el precio.");
        }

        Categoria categoria = categoriaRepository.findById(request.getCategoriaId())
                .orElseThrow(() -> new RuntimeException(
                        "La categoría no existe"
                ));

        productoMapper.updateEntity(
                producto,
                request,
                categoria
        );

        producto = productoRepository.save(producto);

        return productoMapper.toResponse(producto);
    }

    @Transactional
    public void eliminar(Integer id) {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "El producto no existe"
                ));

        productoRepository.delete(producto);
    }
}

