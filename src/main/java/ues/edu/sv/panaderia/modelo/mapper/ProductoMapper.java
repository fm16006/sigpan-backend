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
                .codigo(request.getCodigo())
                .nombre(request.getNombre())
                .descripcion(request.getDescripcion())
                .precio(request.getPrecio())
                .categoria(categoria)
                .activo(true)
                .stockMinimo(request.getStockMinimo() == null ? 0 : request.getStockMinimo())
                .unidadVenta(request.getUnidadVenta())
                .alergenos(request.getAlergenos())
                .especialidad(request.getEspecialidad())
                .build();
    }

    public void updateEntity(
            Producto producto,
            ProductoRequest request,
            Categoria categoria
    ) {

        producto.setCodigo(request.getCodigo());
        producto.setNombre(request.getNombre());
        producto.setDescripcion(request.getDescripcion());
        producto.setPrecio(request.getPrecio());
        producto.setCategoria(categoria);
        if (request.getStockMinimo() != null) {
            producto.setStockMinimo(request.getStockMinimo());
        }
        producto.setUnidadVenta(request.getUnidadVenta());
        producto.setAlergenos(request.getAlergenos());
        producto.setEspecialidad(request.getEspecialidad());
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
                .disponible(disponible(producto))
                .agotado(disponible(producto) <= 0)
                .stockMinimo(producto.getStockMinimo())
                .codigo(producto.getCodigo())
                .unidadVenta(producto.getUnidadVenta())
                .alergenos(producto.getAlergenos())
                .especialidad(producto.getEspecialidad())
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
                .agotado(inventarioProducto.getCantidad().intValue() <= 0)
                . stockMinimo(producto.getStockMinimo())
                .codigo(producto.getCodigo())
                .unidadVenta(producto.getUnidadVenta())
                .alergenos(producto.getAlergenos())
                .especialidad(producto.getEspecialidad())
                .build();
    }

    private int disponible(Producto producto) {
        return producto.getInventario() == null ? 0 : producto.getInventario().getCantidad().intValue();
    }
}

