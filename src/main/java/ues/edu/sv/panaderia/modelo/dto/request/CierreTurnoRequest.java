package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CierreTurnoRequest {

    @NotNull(message = "El efectivo contado es obligatorio.")
    @DecimalMin(value = "0.00", message = "El efectivo contado no puede ser negativo.")
    private BigDecimal efectivoContado;

    @Size(max = 255, message = "La observación admite hasta 255 caracteres.")
    private String observacion;
}
