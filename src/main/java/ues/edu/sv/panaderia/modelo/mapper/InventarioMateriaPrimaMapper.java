package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;

@Component
public class InventarioMateriaPrimaMapper {

    public InventarioMateriaPrima toEntity(
            InventarioMateriaPrimaRequest request,
            MateriaPrima materiaPrima,
            Sucursal sucursal
    ) {

        return InventarioMateriaPrima.builder()
                .materiaPrima(materiaPrima)
                .sucursal(sucursal)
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
                .sucursalId(inventario.getSucursal() == null ? null : inventario.getSucursal().getId())
                .sucursal(inventario.getSucursal() == null ? null : inventario.getSucursal().getNombre())
                .cantidad(
                        inventario.getCantidad()
                )
                .fechaActualizacion(
                        inventario.getFechaActualizacion()
                )
                .build();
    }

    /** Existencia del negocio: la suma de todas las sucursales (sin id de inventario ni sucursal). */
    public InventarioMateriaPrimaResponse toResponseTotal(MateriaPrima materiaPrima, java.math.BigDecimal cantidad) {

        return InventarioMateriaPrimaResponse.builder()
                .materiaPrimaId(materiaPrima.getId())
                .materiaPrima(materiaPrima.getNombre())
                .cantidad(cantidad)
                .build();
    }
}
