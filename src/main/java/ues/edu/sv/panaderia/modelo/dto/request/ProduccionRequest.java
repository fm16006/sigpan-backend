package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProduccionRequest {

    @NotNull(message = "El producto es obligatorio")
    private Integer productoId;

    @NotNull(message = "La formula es obligatoria")
    private Integer formulaId;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor que cero")
    private Integer cantidad;

    /** Sucursal donde se produce; si se omite, la del usuario que registra (o la principal). */
    private Integer sucursalId;

    private String comentario;

    @NotNull(message = "La fecha planificada es obligatoria")
    @FutureOrPresent(message = "La fecha planificada no puede estar en el pasado")
    private LocalDate fechaPlanificada;
}
