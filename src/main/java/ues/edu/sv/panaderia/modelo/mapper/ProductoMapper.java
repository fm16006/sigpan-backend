package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;

@Component
public class ProductoMapper {

    public Producto toEntity(
            ProductoRequest request,
            Categoria categoria
    ) {

        return Producto.builder()
                .nombre(request.getNombre())
                .descripcion(request.getDescripcion())
                .precio(request.getPrecio())
                .categoria(categoria)
                .activo(true)
                .build();
    }

    public void updateEntity(
            Producto producto,
            ProductoRequest request,
            Categoria categoria
    ) {

        producto.setNombre(request.getNombre());
        producto.setDescripcion(request.getDescripcion());
        producto.setPrecio(request.getPrecio());
        producto.setCategoria(categoria);
    }

    public ProductoResponse toResponse(Producto producto) {

        return ProductoResponse.builder()
                .id(producto.getId())
                .nombre(producto.getNombre())
                .descripcion(producto.getDescripcion())
                .precio(producto.getPrecio())
                .categoriaId(producto.getCategoria().getId())
                .categoria(producto.getCategoria().getNombre())
                .activo(producto.getActivo())
                .imagenUrl(producto.getImagenUrl())
                .build();
    }

    public ProductoResponse toResponse(Producto producto, InventarioProducto inventarioProducto) {

        return ProductoResponse.builder()
                .id(producto.getId())
                .nombre(producto.getNombre())
                .descripcion(producto.getDescripcion())
                .precio(producto.getPrecio())
                .categoriaId(producto.getCategoria().getId())
                .categoria(producto.getCategoria().getNombre())
                .activo(producto.getActivo())
                .imagenUrl(producto.getImagenUrl())
                .disponible(inventarioProducto.getCantidad().intValue())
                .build();
    }
}

