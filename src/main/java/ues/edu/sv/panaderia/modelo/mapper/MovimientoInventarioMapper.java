package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.MovimientoProducto;

@Component
public class MovimientoInventarioMapper {

    public MovimientoInventario toEntity(
            MovimientoInventarioRequest request,
            InventarioMateriaPrima inventario
    ) {

        return MovimientoInventario.builder()
                .inventario(inventario)
                .tipo(request.getTipo())
                .cantidad(request.getCantidad())
                .motivo(request.getMotivo())
                .build();
    }

    public MovimientoInventarioResponse toResponse(
            MovimientoInventario movimiento
    ) {

        return MovimientoInventarioResponse.builder()
                .id(movimiento.getId())
                .inventarioId(
                        movimiento.getInventario().getId()
                )
                .materiaPrimaId(
                        movimiento.getInventario()
                                .getMateriaPrima()
                                .getId()
                )
                .materiaPrima(
                        movimiento.getInventario()
                                .getMateriaPrima()
                                .getNombre()
                )
                .tipo(movimiento.getTipo())
                .cantidad(movimiento.getCantidad())
                .fecha(movimiento.getFecha())
                .motivo(movimiento.getMotivo())
                .build();
    }

    public MovimientoProducto toEntity(
            MovimientoProductoRequest request,
            InventarioProducto inventario
    ) {

        return MovimientoProducto.builder()
                .inventario(inventario)
                .tipo(request.getTipo())
                .cantidad(request.getCantidad())
                .motivo(request.getMotivo())
                .build();
    }

    public MovimientoProductoResponse toResponse(
            MovimientoProducto movimiento
    ) {

        return MovimientoProductoResponse.builder()
                .id(movimiento.getId())
                .inventarioId(
                        movimiento.getInventario().getId()
                )
                .productoId(
                        movimiento.getInventario()
                                .getProducto()
                                .getId()
                )
                .producto(
                        movimiento.getInventario()
                                .getProducto()
                                .getNombre()
                )
                .tipo(movimiento.getTipo())
                .cantidad(movimiento.getCantidad())
                .fecha(movimiento.getFecha())
                .motivo(movimiento.getMotivo())
                .build();
    }
}
