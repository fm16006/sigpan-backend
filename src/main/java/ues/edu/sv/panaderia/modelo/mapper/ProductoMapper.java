package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;

import java.math.BigDecimal;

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
                .disponiblePos(request.getDisponiblePos() == null || request.getDisponiblePos())
                .disponibleTienda(request.getDisponibleTienda() == null || request.getDisponibleTienda())
                .exentoIva(Boolean.TRUE.equals(request.getExentoIva()))
                .stockMinimo(request.getStockMinimo() == null ? 0 : request.getStockMinimo())
                .unidadVenta(request.getUnidadVenta())
                .alergenos(request.getAlergenos())
                .especialidad(request.getEspecialidad())
                .tipo(request.getTipo() == null ? TipoProducto.ELABORADO : request.getTipo())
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
        if (request.getTipo() != null) {
            producto.setTipo(request.getTipo());
        }
        if (request.getDisponiblePos() != null) {
            producto.setDisponiblePos(request.getDisponiblePos());
        }
        if (request.getDisponibleTienda() != null) {
            producto.setDisponibleTienda(request.getDisponibleTienda());
        }
        if (request.getExentoIva() != null) {
            producto.setExentoIva(request.getExentoIva());
        }
    }

    /** Sin datos de existencia (alta de un producto, bitacora): disponible en cero. */
    public ProductoResponse toResponse(Producto producto) {

        return toResponse(producto, BigDecimal.ZERO, null);
    }

    public ProductoResponse toResponse(Producto producto, InventarioProducto inventarioProducto) {

        return toResponse(producto, inventarioProducto.getCantidad(),
                inventarioProducto.getSucursal() == null ? null : inventarioProducto.getSucursal().getId());
    }

    /**
     * Respuesta con la existencia de una sucursal ({@code sucursalId}) o la suma de todas
     * ({@code sucursalId} null); `disponible` y `agotado` salen de esa existencia.
     */
    public ProductoResponse toResponse(Producto producto, BigDecimal existencia, Integer sucursalId) {

        int disponible = existencia == null ? 0 : existencia.intValue();

        return ProductoResponse.builder()
                .id(producto.getId())
                .nombre(producto.getNombre())
                .descripcion(producto.getDescripcion())
                .precio(producto.getPrecio())
                .categoriaId(producto.getCategoria().getId())
                .categoria(producto.getCategoria().getNombre())
                .activo(producto.getActivo())
                .imagenUrl(producto.getImagenUrl())
                .disponiblePos(producto.getDisponiblePos())
                .disponibleTienda(producto.getDisponibleTienda())
                .disponible(disponible)
                .sucursalId(sucursalId)
                .agotado(disponible <= 0)
                .stockMinimo(producto.getStockMinimo())
                .codigo(producto.getCodigo())
                .unidadVenta(producto.getUnidadVenta())
                .alergenos(producto.getAlergenos())
                .especialidad(producto.getEspecialidad())
                .tipo(producto.getTipo())
                .exentoIva(producto.getExentoIva())
                .build();
    }
}
