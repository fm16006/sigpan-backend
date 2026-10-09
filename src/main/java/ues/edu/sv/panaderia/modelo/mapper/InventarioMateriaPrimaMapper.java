package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;

@Component
public class InventarioMateriaPrimaMapper {

    public InventarioMateriaPrima toEntity(
            InventarioMateriaPrimaRequest request,
            MateriaPrima materiaPrima
    ) {

        return InventarioMateriaPrima.builder()
                .materiaPrima(materiaPrima)
                .cantidadMinima(request.getCantidadMinima())
                .build();
    }

    public InventarioMateriaPrimaResponse toResponse(
            InventarioMateriaPrima inventario
    ) {

        return InventarioMateriaPrimaResponse.builder()
                .id(inventario.getId())
                .materiaPrimaId(
                        inventario.getMateriaPrima().getId()
                )
                .materiaPrima(
                        inventario.getMateriaPrima().getNombre()
                )
                .cantidad(
                        inventario.getCantidad()
                )
                .cantidadMinima(
                        inventario.getCantidadMinima()
                )
                .fechaActualizacion(
                        inventario.getFechaActualizacion()
                )
                .build();
    }
}
