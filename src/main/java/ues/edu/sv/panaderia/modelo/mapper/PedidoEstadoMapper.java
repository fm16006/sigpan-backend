package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.response.PedidoEstadoResponse;
import ues.edu.sv.panaderia.modelo.entity.PedidoEstado;

@Component
public class PedidoEstadoMapper {

    public PedidoEstadoResponse toResponse(
            PedidoEstado pedidoEstado
    ) {

        return PedidoEstadoResponse.builder()
                .id(pedidoEstado.getId())
                .ventaId(pedidoEstado.getVenta().getId())
                .estado(pedidoEstado.getEstado())
                .fecha(pedidoEstado.getFecha())
                .comentario(pedidoEstado.getComentario())
                .usuario(pedidoEstado.getUsuario() != null ? pedidoEstado.getUsuario().getNombre() : null)
                .build();
    }
}
