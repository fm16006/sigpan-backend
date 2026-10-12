package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioProductoRequest {

    private Integer productoId;

    private BigDecimal cantidadMinima;
}
