package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Una línea de traslado: una materia prima O un producto, con la cantidad a mover. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrasladoLineaRequest {

    private Integer materiaPrimaId;

    private Integer productoId;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor que cero")
    @Digits(integer = 7, fraction = 3, message = "La cantidad admite hasta 7 enteros y 3 decimales")
    private BigDecimal cantidad;
}
