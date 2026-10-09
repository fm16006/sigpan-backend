package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Promocion;
import ues.edu.sv.panaderia.modelo.entity.PromocionProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;

@Component
public class PromocionProductoMapper {

    public PromocionProducto toEntity(
            PromocionProductoRequest request,
            Promocion promocion,
            Producto producto
    ) {

        return PromocionProducto.builder()
                .promocion(promocion)
                .producto(producto)
                .build();
    }

    public void updateEntity(
            PromocionProducto promocionProducto,
            PromocionProductoRequest request,
            Promocion promocion,
            Producto producto
    ) {

        promocionProducto.setPromocion(promocion);
        promocionProducto.setProducto(producto);
    }

    public PromocionProductoResponse toResponse(
            PromocionProducto promocionProducto
    ) {

        return PromocionProductoResponse.builder()
                .id(promocionProducto.getId())
                .promocionId(
                        promocionProducto.getPromocion().getId()
                )
                .promocion(
                        promocionProducto.getPromocion().getNombre()
                )
                .productoId(
                        promocionProducto.getProducto().getId()
                )
                .producto(
                        promocionProducto.getProducto().getNombre()
                )
                .build();
    }
}

