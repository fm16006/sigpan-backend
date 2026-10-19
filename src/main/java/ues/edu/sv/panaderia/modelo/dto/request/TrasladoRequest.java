package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrasladoRequest {

    @NotNull(message = "La sucursal de origen es obligatoria")
    private Integer sucursalOrigenId;

    @NotNull(message = "La sucursal de destino es obligatoria")
    private Integer sucursalDestinoId;

    /** Si se omite, la fecha de hoy. No puede ser futura. */
    private LocalDate fecha;

    @Size(max = 255, message = "La nota no puede tener más de 255 caracteres")
    private String nota;

    @NotEmpty(message = "El traslado debe tener al menos una línea")
    @Valid
    private List<TrasladoLineaRequest> lineas;
}
