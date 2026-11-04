package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaDetalleResponse {

    private Integer id;

    private Integer ventaId;

    private Integer productoId;

    private String producto;

    private Integer cantidad;

    private BigDecimal precio;

    private BigDecimal descuento;

    private BigDecimal subtotal;

    /** Regla del motor que originó el descuento (TIPO:ID), o null. */
    private String reglaAplicada;

    /** La linea era exenta de IVA al venderse. */
    private Boolean exento;

    /** Precio unitario sin IVA (4 decimales), segun la configuracion guardada en la venta. */
    private BigDecimal precioUnitarioSinIva;

    /** HU-36: tipo de item (CAT-011) y unidad de medida (CAT-014) del DTE. */
    private Integer tipoItem;

    private Integer uniMedida;
}
