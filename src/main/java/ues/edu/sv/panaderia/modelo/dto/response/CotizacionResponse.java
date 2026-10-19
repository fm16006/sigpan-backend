package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/** Resultado del motor de promociones para una canasta. No guarda nada. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CotizacionResponse {

    private List<LineaCotizadaResponse> lineas;

    private BigDecimal subtotal;

    private BigDecimal descuento;

    private BigDecimal total;

    private BigDecimal ahorro;

    /** Regla ganadora en formato TIPO:ID, o null si ninguna aplica. */
    private String reglaAplicada;

    private List<ReglaDescartadaResponse> descartadas;
}
