package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Produccion;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;

@Component
public class ProduccionMapper {

    public Produccion toEntity(
            ProduccionRequest request,
            Producto producto,
            Formula formula,
            Sucursal sucursal
    ) {

        return Produccion.builder()
                .producto(producto)
                .sucursal(sucursal)
                .formula(formula)
                .cantidad(request.getCantidad())
                .comentario(request.getComentario())
                .fechaPlanificada(request.getFechaPlanificada())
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
                .formulaId(produccion.getFormula().getId())
                .formula(produccion.getFormula().getNombre())
                .cantidad(produccion.getCantidad())
                .estado(produccion.getEstado())
                .fecha(produccion.getFecha())
                .comentario(produccion.getComentario())
                .fechaPlanificada(produccion.getFechaPlanificada())
                .formulaVersion(produccion.getFormulaVersion())
                .cantidadPlanificada(produccion.cantidadPlanificada())
                .cantidadObtenida(produccion.getCantidadObtenida())
                .mermaProceso(produccion.getMermaProceso())
                .faltantes(produccion.getFaltantes())
                .build();
    }
}
