package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UnidadMateriaPrimaRequest(
        @NotBlank(message = "El nombre de la unidad es obligatorio")
        @Size(max = 30, message = "El nombre no puede tener mas de 30 caracteres")
        String nombre,
        @NotNull(message = "El factor es obligatorio")
        @DecimalMin(value = "0.0001", message = "El factor debe ser mayor que cero")
        BigDecimal factor
) {
}
