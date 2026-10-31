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
public class MateriaPrimaResponse {

    private Integer id;

    private String nombre;

    private String descripcion;

    private String unidadMedida;

    private BigDecimal precio;

    private Boolean activo;

    private BigDecimal stockMinimo;
    private BigDecimal puntoReorden;
    private BigDecimal cantidadReorden;

}

