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

    /** Total a pagar. Ya incluye el IVA, vaya o no incluido en los precios. */
    private BigDecimal total;

    private BigDecimal ahorro;

    /** Configuracion del IVA con la que se calculo la cotizacion. */
    private Boolean aplicaIva;

    private Boolean ivaIncluido;

    /** Porcentaje (13.00 = 13 %). */
    private BigDecimal tasaIva;

    private BigDecimal ventasGravadas;

    private BigDecimal ventasExentas;

    private BigDecimal iva;

    /** Regla ganadora en formato TIPO:ID, o null si ninguna aplica. */
    private String reglaAplicada;

    private List<ReglaDescartadaResponse> descartadas;

    /** HU-33: solo en la cotizacion del carrito. */
    private List<SugerenciaResponse> sugerencias;
}
