package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;

import java.math.BigDecimal;

@Component
public class InventarioProductoMapper {

    public InventarioProducto toEntity(
            InventarioProductoRequest request,
            Producto producto,
            Sucursal sucursal
    ) {

        return InventarioProducto.builder()
                .producto(producto)
                .sucursal(sucursal)
                .build();
    }

    public InventarioProductoResponse toResponse(
            InventarioProducto inventario
    ) {

        return InventarioProductoResponse.builder()
                .id(inventario.getId())
                .productoId(
                        inventario.getProducto().getId()
                )
                .producto(
                        inventario.getProducto().getNombre()
                )
                .sucursalId(inventario.getSucursal() == null ? null : inventario.getSucursal().getId())
                .sucursal(inventario.getSucursal() == null ? null : inventario.getSucursal().getNombre())
                .cantidad(
                        inventario.getCantidad()
                )
                .fechaActualizacion(
                        inventario.getFechaActualizacion()
                )
                .build();
    }

    /** Existencia del negocio: la suma de todas las sucursales (sin id de inventario ni sucursal). */
    public InventarioProductoResponse toResponseTotal(Producto producto, BigDecimal cantidad) {

        return InventarioProductoResponse.builder()
                .productoId(producto.getId())
                .producto(producto.getNombre())
                .cantidad(cantidad)
                .build();
    }
}
