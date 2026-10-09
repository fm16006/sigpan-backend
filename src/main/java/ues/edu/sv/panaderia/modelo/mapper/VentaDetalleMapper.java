package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.VentaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;

@Component
public class VentaDetalleMapper {

    public VentaDetalle toEntity(
            VentaDetalleRequest request,
            Venta venta,
            Producto producto
    ) {

        return VentaDetalle.builder()
                .venta(venta)
                .producto(producto)
                .cantidad(request.getCantidad())
                .precio(producto.getPrecio())
                .build();
    }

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
                .build();
    }
}
