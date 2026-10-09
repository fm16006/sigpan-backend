package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormulaDetalleResponse {

    private Integer id;

    private Integer formulaId;

    private String formula;

    private Integer materiaPrimaId;

    private String materiaPrima;

    private String unidadMedida;

    private BigDecimal cantidad;
}

