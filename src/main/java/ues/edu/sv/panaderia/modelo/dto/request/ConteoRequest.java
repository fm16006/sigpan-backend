package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/** HU-54: lo contado de un insumo; nulo lo deja sin contar. */
public record ConteoRequest(
        @NotNull(message = "El insumo es obligatorio") Integer materiaPrimaId,
        @PositiveOrZero(message = "Lo contado no puede ser negativo") BigDecimal contado
) {
}
