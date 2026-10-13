package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.persistence.Column;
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
public class MateriaPrimaRequest {

    private String nombre;

    private String descripcion;

    private String unidadMedida;

    private BigDecimal precio;

    private Integer stockMinimo;
}

