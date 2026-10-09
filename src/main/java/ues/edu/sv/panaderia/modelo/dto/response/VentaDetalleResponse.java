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
}
