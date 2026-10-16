package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.ProduccionDetalle;

@Component
public class ProduccionDetalleMapper {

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
