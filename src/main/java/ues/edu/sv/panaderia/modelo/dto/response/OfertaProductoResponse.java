package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/** HU-30: ofertas de un producto, iguales en la tienda en linea y en el punto de venta. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfertaProductoResponse {

    private Integer productoId;

    private BigDecimal precioOriginal;

    /** Precio de una unidad con el mejor descuento directo; nulo si no hay. */
    private BigDecimal precioOferta;

    private List<Oferta> ofertas;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Oferta {

        /** DESCUENTO, LIQUIDACION, COMBO o ESCALA. */
        private String tipo;

        /** Regla del motor (PROMOCION:5, COMBO:2...). */
        private String regla;

        private String etiqueta;

        private BigDecimal precio;
    }
}
