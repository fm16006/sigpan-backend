package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AperturaTurnoRequest {

    /** Si no viene, la primera caja activa. */
    private Integer cajaId;

    @NotNull(message = "El fondo inicial es obligatorio.")
    @DecimalMin(value = "0.00", message = "El fondo inicial no puede ser negativo.")
    private BigDecimal fondoInicial;
}
