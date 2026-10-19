package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioMateriaPrimaResponse {

    private Integer id;

    private Integer materiaPrimaId;

    private String materiaPrima;

    /** Sucursal de la existencia; null cuando la respuesta suma todas las sucursales. */
    private Integer sucursalId;

    private String sucursal;

    private BigDecimal cantidad;

    private BigDecimal cantidadMinima;

    private LocalDateTime fechaActualizacion;
}
