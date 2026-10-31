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
public class FormulaResponse {

    private Integer id;

    private String nombre;

    private String descripcion;

    private BigDecimal cantidadProduccion;

    private BigDecimal porcentajeMerma;

    private Integer productoId;

    private String producto;
    private Integer version;
}

