package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;

@Component
public class VentaDetalleMapper {

    public VentaDetalleResponse toResponse(
            VentaDetalle detalle
    ) {

        return VentaDetalleResponse.builder()
                .id(detalle.getId())
                .ventaId(detalle.getVenta().getId())
                .productoId(detalle.getProducto().getId())
                .producto(detalle.getProducto().getNombre())
                .cantidad(detalle.getCantidad())
                .precio(detalle.getPrecio())
                .descuento(detalle.getDescuento())
                .subtotal(detalle.getSubtotal())
                .reglaAplicada(detalle.getReglaAplicada())
                .build();
    }
}
