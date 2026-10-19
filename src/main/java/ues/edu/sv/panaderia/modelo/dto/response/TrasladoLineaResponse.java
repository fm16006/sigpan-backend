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
public class TrasladoLineaResponse {

    private Integer id;

    /** MATERIA_PRIMA o PRODUCTO. */
    private String tipo;

    private Integer materiaPrimaId;

    private Integer productoId;

    private String item;

    private String unidad;

    private BigDecimal cantidad;

    /** Costo promedio de la sucursal de origen con el que entró al destino. */
    private BigDecimal costoUnitario;

    private BigDecimal subtotal;
}
