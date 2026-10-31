package ues.edu.sv.panaderia.modelo.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LiquidacionResponse {

    private Integer id;

    private Integer productoId;

    private String producto;

    private Integer umbral;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime horaInicio;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime horaFin;

    private BigDecimal porcentaje;

    private Integer prioridad;

    private Boolean activo;

    /** Rige ahora: dentro del horario y con existencia sobre el umbral. */
    private Boolean vigente;

    private Integer existencia;
}
