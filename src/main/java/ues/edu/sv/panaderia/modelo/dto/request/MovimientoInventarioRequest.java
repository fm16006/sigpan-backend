package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoInventarioRequest {

    /**
     * Inventario a mover. Alternativa: indicar {@code materiaPrimaId},
     * y su inventario se abre si todavia no existe.
     */
    private Integer inventarioId;

    private Integer materiaPrimaId;


    @NotBlank(message = "El tipo es obligatorio")
    private String tipo;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor que cero")
    private BigDecimal cantidad;

    private String motivo;

    @Size(max = 50, message = "El documento no puede tener mas de 50 caracteres")
    private String documento;

    @PositiveOrZero(message = "El costo no puede ser negativo")
    private  BigDecimal costoInicial;

}
