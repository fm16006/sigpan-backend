package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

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

    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @NotNull(message = "La descripcion es obligatoria")
    private String descripcion;

    @NotBlank(message = "La unidad de medida es obligatoria")
    private String unidadMedida;

    @PositiveOrZero(message = "El precio no puede ser negativo")
    private BigDecimal precio;

    @PositiveOrZero(message = "El stock minimo no puede ser negativo")
    private BigDecimal stockMinimo;

    @PositiveOrZero(message = "El punto de reorden no puede ser negativo")
    private BigDecimal puntoReorden;

    @PositiveOrZero(message = "La cantidad de reorden no puede ser negativa")
    private BigDecimal cantidadReorden;
}

