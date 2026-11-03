package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

/** HU-68: pasar el turno abierto a otro cajero sin cerrarlo. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CambioCajeroRequest {

    @NotNull(message = "Elegí el cajero que recibe la caja.")
    private Integer nuevoCajeroId;

    @Size(max = 255, message = "La nota admite hasta 255 caracteres.")
    private String nota;
}
