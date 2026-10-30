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
public class CompraLineaResponse {

    private Integer id;

    private Integer materiaPrimaId;

    private Integer productoId;

    /** Nombre de la materia prima o del producto comprado. */
    private String item;

    /** Unidad de medida (materia prima) o de venta (producto). */
    private String unidad;

    private BigDecimal cantidad;

    private BigDecimal costoUnitario;

    private BigDecimal subtotal;
    private String lote;
    private java.time.LocalDate fechaVencimiento;
    /** Unidad y cantidad como venian en la factura. */
    private String unidadCompra;
    private BigDecimal cantidadCompra;
}
