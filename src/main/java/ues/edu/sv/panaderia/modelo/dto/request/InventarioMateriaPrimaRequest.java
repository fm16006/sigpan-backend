package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioMateriaPrimaRequest {

    private Integer materiaPrimaId;

    private BigDecimal cantidadMinima;

    /** Sucursal del inventario; si se omite, la del usuario (o la principal). */
    private Integer sucursalId;
}
