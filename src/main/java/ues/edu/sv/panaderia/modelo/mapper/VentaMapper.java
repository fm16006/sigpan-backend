package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.VentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.List;

@Component
public class VentaMapper {

    public Venta toEntity(
            VentaRequest request,
            Usuario usuario
    ) {

        return Venta.builder()
                .usuario(usuario)
                .tipo(request.getTipo())
                .build();
    }

    public VentaResponse toResponse(Venta venta) {

        return VentaResponse.builder()
                .id(venta.getId())
                .usuarioId(
                        venta.getUsuario() != null
                                ? venta.getUsuario().getId()
                                : null
                )
                .usuario(
                        venta.getUsuario() != null
                                ? venta.getUsuario().getNombre()
                                : null
                )
                .tipo(venta.getTipo())
                .estado(venta.getEstado())
                .fecha(venta.getFecha())
                .subtotal(venta.getSubtotal())
                .descuento(venta.getDescuento())
                .total(venta.getTotal())
                .build();
    }

    public VentaResponse toResponse(
            Venta venta,
            List<VentaDetalleResponse> detalles
    ) {

        VentaResponse response = toResponse(venta);
        response.setDetalles(detalles);
        return response;
    }
}
