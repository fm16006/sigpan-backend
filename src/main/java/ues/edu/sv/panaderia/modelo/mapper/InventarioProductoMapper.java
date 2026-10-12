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

@Component
public class InventarioProductoMapper {

    public InventarioProducto toEntity(
            InventarioProductoRequest request,
            Producto producto
    ) {

        return InventarioProducto.builder()
                .producto(producto)
                .cantidadMinima(request.getCantidadMinima())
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
                .cantidad(
                        inventario.getCantidad()
                )
                .cantidadMinima(
                        inventario.getCantidadMinima()
                )
                .fechaActualizacion(
                        inventario.getFechaActualizacion()
                )
                .build();
    }
}
