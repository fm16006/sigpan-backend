package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.ComboDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;
import ues.edu.sv.panaderia.modelo.entity.Producto;

@Component
public class ComboDetalleMapper {

    public ComboDetalle toEntity(
            ComboDetalleRequest request,
            Combo combo,
            Producto producto
    ) {

        return ComboDetalle.builder()
                .combo(combo)
                .producto(producto)
                .cantidad(request.getCantidad())
                .build();
    }

    public void updateEntity(
            ComboDetalle detalle,
            ComboDetalleRequest request,
            Combo combo,
            Producto producto
    ) {

        detalle.setCombo(combo);
        detalle.setProducto(producto);
        detalle.setCantidad(request.getCantidad());
    }

    public ComboDetalleResponse toResponse(
            ComboDetalle detalle
    ) {

        return ComboDetalleResponse.builder()
                .id(detalle.getId())
                .comboId(detalle.getCombo().getId())
                .combo(detalle.getCombo().getNombre())
                .productoId(detalle.getProducto().getId())
                .producto(detalle.getProducto().getNombre())
                .cantidad(detalle.getCantidad())
                .build();
    }
}

