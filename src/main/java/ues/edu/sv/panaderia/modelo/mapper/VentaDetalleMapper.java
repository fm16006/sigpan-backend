package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.service.CalculadoraIva;

@Component
public class VentaDetalleMapper {

    public VentaDetalleResponse toResponse(
            VentaDetalle detalle
    ) {

        Venta venta = detalle.getVenta();
        boolean exento = Boolean.TRUE.equals(detalle.getExento());

        return VentaDetalleResponse.builder()
                .id(detalle.getId())
                .ventaId(venta.getId())
                .productoId(detalle.getProducto().getId())
                .producto(detalle.getProducto().getNombre())
                .cantidad(detalle.getCantidad())
                .precio(detalle.getPrecio())
                .descuento(detalle.getDescuento())
                .subtotal(detalle.getSubtotal())
                .reglaAplicada(detalle.getReglaAplicada())
                .exento(exento)
                // Siempre con la configuracion guardada en la venta, nunca con la vigente de la empresa.
                .precioUnitarioSinIva(CalculadoraIva.precioSinIva(detalle.getPrecio(), exento,
                        !Boolean.FALSE.equals(venta.getAplicaIva()), !Boolean.FALSE.equals(venta.getIvaIncluido()),
                        venta.getTasaIvaAplicada()))
                .tipoItem(detalle.getTipoItem())
                .uniMedida(detalle.getUniMedida())
                .build();
    }
}
