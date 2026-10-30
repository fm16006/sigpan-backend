package ues.edu.sv.panaderia.modelo.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LiquidacionRequest {

    @NotNull(message = "El producto es obligatorio.")
    private Integer productoId;

    @NotNull(message = "El umbral es obligatorio.")
    @Min(value = 0, message = "El umbral no puede ser negativo.")
    private Integer umbral;

    @NotNull(message = "La hora de inicio es obligatoria.")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime horaInicio;

    @NotNull(message = "La hora de cierre es obligatoria.")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime horaFin;

    @NotNull(message = "El porcentaje es obligatorio.")
    @DecimalMin(value = "0.01", message = "El porcentaje debe ser mayor que 0.")
    @DecimalMax(value = "90.00", message = "El porcentaje no puede pasar de 90.")
    private BigDecimal porcentaje;

    private Integer prioridad;

    private Boolean activo;
}
