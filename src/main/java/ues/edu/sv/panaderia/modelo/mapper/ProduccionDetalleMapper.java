package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Produccion;
import ues.edu.sv.panaderia.modelo.entity.ProduccionDetalle;

@Component
public class ProduccionDetalleMapper {

    public ProduccionDetalle toEntity(
            ProduccionDetalleRequest request,
            Produccion produccion,
            MateriaPrima materiaPrima
    ) {

        return ProduccionDetalle.builder()
                .produccion(produccion)
                .materiaPrima(materiaPrima)
                .cantidad(request.getCantidad())
                .build();
    }

    public ProduccionDetalleResponse toResponse(
            ProduccionDetalle detalle
    ) {

        return ProduccionDetalleResponse.builder()
                .id(detalle.getId())
                .produccionId(
                        detalle.getProduccion().getId()
                )
                .materiaPrimaId(
                        detalle.getMateriaPrima().getId()
                )
                .materiaPrima(
                        detalle.getMateriaPrima().getNombre()
                )
                .cantidad(detalle.getCantidad())
                .build();
    }
}
