package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.Producto;

@Component
public class FormulaMapper {

    public Formula toEntity(
            FormulaRequest request,
            Producto producto
    ) {

        return Formula.builder()
                .nombre(request.getNombre())
                .descripcion(request.getDescripcion())
                .cantidadProduccion(request.getCantidadProduccion())
                .producto(producto)
                .build();
    }

    public void updateEntity(
            Formula formula,
            FormulaRequest request,
            Producto producto
    ) {

        formula.setNombre(request.getNombre());
        formula.setDescripcion(request.getDescripcion());
        formula.setCantidadProduccion(
                request.getCantidadProduccion()
        );
        formula.setProducto(producto);
    }

    public FormulaResponse toResponse(Formula formula) {

        return FormulaResponse.builder()
                .id(formula.getId())
                .nombre(formula.getNombre())
                .descripcion(formula.getDescripcion())
                .cantidadProduccion(
                        formula.getCantidadProduccion()
                )
                .productoId(
                        formula.getProducto().getId()
                )
                .producto(
                        formula.getProducto().getNombre()
                )
                .build();
    }
}

