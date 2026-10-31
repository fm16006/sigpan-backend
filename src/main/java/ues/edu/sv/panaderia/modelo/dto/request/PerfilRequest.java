package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** HU-15: solo lo necesario para procesar y entregar el pedido. */
public record PerfilRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100, message = "El nombre no puede tener más de 100 caracteres")
        String nombre,
        @Size(max = 30, message = "El teléfono no puede tener más de 30 caracteres")
        String telefono
) {
}
