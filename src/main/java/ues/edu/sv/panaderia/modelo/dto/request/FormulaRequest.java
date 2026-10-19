package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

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
public class FormulaRequest {

    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @NotBlank(message = "La descripcion es obligatoria")
    private String descripcion;

    @NotNull(message = "La cantidad producida es obligatoria")
    @Positive(message = "La cantidad producida debe ser mayor que cero")
    private BigDecimal cantidadProduccion;

    @NotNull(message = "El producto es obligatorio")
    private Integer productoId;

    /** Merma esperada de proceso en porcentaje. Si no se envia, se guarda 0. */
    @DecimalMin(value = "0", message = "La merma no puede ser negativa")
    @DecimalMax(value = "100", message = "La merma no puede ser mayor que 100")
    private BigDecimal porcentajeMerma;
}
