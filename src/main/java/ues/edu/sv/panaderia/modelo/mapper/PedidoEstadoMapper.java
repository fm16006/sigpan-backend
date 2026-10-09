package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.PedidoEstadoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PedidoEstadoResponse;
import ues.edu.sv.panaderia.modelo.entity.PedidoEstado;
import ues.edu.sv.panaderia.modelo.entity.Venta;

@Component
public class PedidoEstadoMapper {

    public PedidoEstado toEntity(
            PedidoEstadoRequest request,
            Venta venta
    ) {

        return PedidoEstado.builder()
                .venta(venta)
                .estado(request.getEstado())
                .comentario(request.getComentario())
                .build();
    }

    public PedidoEstadoResponse toResponse(
            PedidoEstado pedidoEstado
    ) {

        return PedidoEstadoResponse.builder()
                .id(pedidoEstado.getId())
                .ventaId(pedidoEstado.getVenta().getId())
                .estado(pedidoEstado.getEstado())
                .fecha(pedidoEstado.getFecha())
                .comentario(pedidoEstado.getComentario())
                .build();
    }
}
