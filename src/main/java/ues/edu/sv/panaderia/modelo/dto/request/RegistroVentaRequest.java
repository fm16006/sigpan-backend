package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegistroVentaRequest {

    @NotEmpty(message = "La venta debe tener al menos un producto.")
    @Valid
    private List<LineaVentaRequest> lineas;
}
