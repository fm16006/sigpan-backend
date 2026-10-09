package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Produccion;

@Component
public class ProduccionMapper {

    public Produccion toEntity(
            ProduccionRequest request,
            Producto producto
    ) {

        return Produccion.builder()
                .producto(producto)
                .cantidad(request.getCantidad())
                .comentario(request.getComentario())
                .build();
    }

    public ProduccionResponse toResponse(
            Produccion produccion
    ) {

        return ProduccionResponse.builder()
                .id(produccion.getId())
                .productoId(
                        produccion.getProducto().getId()
                )
                .producto(
                        produccion.getProducto().getNombre()
                )
                .cantidad(produccion.getCantidad())
                .estado(produccion.getEstado())
                .fecha(produccion.getFecha())
                .comentario(produccion.getComentario())
                .build();
    }
}
