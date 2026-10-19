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
public class LineaCotizadaResponse {

    private Integer productoId;

    private Integer cantidad;

    private BigDecimal precioUnitario;

    /** Precio normal por la cantidad (sin descuento). */
    private BigDecimal subtotal;

    private BigDecimal descuento;

    private BigDecimal total;

    /** Regla que originó el descuento de esta linea (TIPO:ID), o null. */
    private String regla;

    /** El producto es exento de IVA. */
    private Boolean exento;
}
