package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.EscalaPrecioRequest;
import ues.edu.sv.panaderia.modelo.dto.response.EscalaPrecioResponse;
import ues.edu.sv.panaderia.modelo.entity.EscalaPrecio;
import ues.edu.sv.panaderia.modelo.entity.Producto;

@Component
public class EscalaPrecioMapper {

    public EscalaPrecio toEntity(EscalaPrecioRequest request, Producto producto) {

        return EscalaPrecio.builder()
                .producto(producto)
                .cantidadMinima(request.getCantidadMinima())
                .precioUnitario(request.getPrecioUnitario())
                .activo(activo(request))
                .build();
    }

    public void updateEntity(EscalaPrecio escala, EscalaPrecioRequest request, Producto producto) {

        escala.setProducto(producto);
        escala.setCantidadMinima(request.getCantidadMinima());
        escala.setPrecioUnitario(request.getPrecioUnitario());
        escala.setActivo(activo(request));
    }

    public EscalaPrecioResponse toResponse(EscalaPrecio escala) {

        return EscalaPrecioResponse.builder()
                .id(escala.getId())
                .productoId(escala.getProducto().getId())
                .producto(escala.getProducto().getNombre())
                .cantidadMinima(escala.getCantidadMinima())
                .precioUnitario(escala.getPrecioUnitario())
                .activo(escala.getActivo())
                .build();
    }

    private boolean activo(EscalaPrecioRequest request) {
        return request.getActivo() == null || request.getActivo();
    }
}
