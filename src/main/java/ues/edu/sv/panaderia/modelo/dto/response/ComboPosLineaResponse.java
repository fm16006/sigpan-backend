package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Una linea de un combo vendible en el punto de venta. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComboPosLineaResponse {

    private Integer productoId;

    private String producto;

    private Integer cantidad;

    /** Precio unitario regular del producto. */
    private BigDecimal precio;
}
