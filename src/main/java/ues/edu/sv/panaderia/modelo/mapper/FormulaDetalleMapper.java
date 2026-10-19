package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaDetalleResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;

@Component
public class FormulaDetalleMapper {

    public FormulaDetalle toEntity(
            FormulaDetalleRequest request,
            Formula formula,
            MateriaPrima materiaPrima
    ) {

        return FormulaDetalle.builder()
                .formula(formula)
                .materiaPrima(materiaPrima)
                .cantidad(request.getCantidad())
                .unidadMedida(materiaPrima.getUnidadMedida())
                .build();
    }

    public void updateEntity(
            FormulaDetalle detalle,
            FormulaDetalleRequest request,
            Formula formula,
            MateriaPrima materiaPrima
    ) {

        detalle.setFormula(formula);
        detalle.setMateriaPrima(materiaPrima);
        detalle.setCantidad(request.getCantidad());
        detalle.setUnidadMedida(materiaPrima.getUnidadMedida());
    }

    public FormulaDetalleResponse toResponse(
            FormulaDetalle detalle
    ) {

        return FormulaDetalleResponse.builder()
                .id(detalle.getId())
                .formulaId(detalle.getFormula().getId())
                .formula(detalle.getFormula().getNombre())
                .materiaPrimaId(
                        detalle.getMateriaPrima().getId()
                )
                .materiaPrima(
                        detalle.getMateriaPrima().getNombre()
                )
                .unidadMedida(detalle.getUnidadMedida())
                .cantidad(detalle.getCantidad())
                .build();
    }
}

