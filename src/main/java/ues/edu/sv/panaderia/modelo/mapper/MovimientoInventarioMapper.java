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

import java.math.BigDecimal;

@Component
public class MovimientoInventarioMapper {

    public MovimientoInventario toEntity(
            MovimientoInventarioRequest request,
            InventarioMateriaPrima inventario
    ) {

        return MovimientoInventario.builder()
                .inventario(inventario)
                .sucursal(inventario.getSucursal())
                .tipo(request.getTipo())
                .cantidad(request.getCantidad())
                .motivo(request.getMotivo())
                .documento(limpiar(request.getDocumento()))
                .costoInicial(request.getCostoInicial())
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
                .sucursalId(movimiento.getSucursal() == null ? null : movimiento.getSucursal().getId())
                .sucursal(movimiento.getSucursal() == null ? null : movimiento.getSucursal().getNombre())
                .tipo(movimiento.getTipo())
                .cantidad(movimiento.getCantidad())
                .fecha(movimiento.getFecha())
                .motivo(movimiento.getMotivo())
                .documento(movimiento.getDocumento())
                .costoInicial(movimiento.getCostoInicial())
                .costoFinal(movimiento.getCostoFinal())
                .build();
    }

    public MovimientoProducto toEntity(
            MovimientoProductoRequest request,
            InventarioProducto inventario
    ) {

        return MovimientoProducto.builder()
                .inventario(inventario)
                .sucursal(inventario.getSucursal())
                .tipo(request.getTipo())
                .cantidad(request.getCantidad())
                .motivo(request.getMotivo())
                .documento(limpiar(request.getDocumento()))
                .costoInicial(request.getCostoInicial())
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
                .sucursalId(movimiento.getSucursal() == null ? null : movimiento.getSucursal().getId())
                .sucursal(movimiento.getSucursal() == null ? null : movimiento.getSucursal().getNombre())
                .tipo(movimiento.getTipo())
                .cantidad(movimiento.getCantidad())
                .fecha(movimiento.getFecha())
                .motivo(movimiento.getMotivo())
                .documento(movimiento.getDocumento())
                .costoInicial(movimiento.getCostoInicial())
                .costoFinal(movimiento.getCostoFinal())
                .build();
    }

    private static String limpiar(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}
