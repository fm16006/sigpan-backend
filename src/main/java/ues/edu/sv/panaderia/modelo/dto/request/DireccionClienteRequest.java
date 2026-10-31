package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DireccionClienteRequest(
        @NotBlank(message = "El nombre de la dirección es obligatorio")
        @Size(max = 40, message = "El nombre no puede tener más de 40 caracteres")
        String alias,
        @NotBlank(message = "La dirección es obligatoria")
        @Size(max = 255, message = "La dirección no puede tener más de 255 caracteres")
        String direccion,
        @Size(max = 255, message = "La referencia no puede tener más de 255 caracteres")
        String referencia,
        @Size(max = 30, message = "El teléfono no puede tener más de 30 caracteres")
        String telefono,
        Boolean predeterminada
) {
}
