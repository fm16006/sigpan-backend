package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** HU-37: motivo y, si quien anula es cajero, las credenciales del administrador que autoriza. */
public record AnulacionVentaRequest(
        @NotBlank(message = "El motivo es obligatorio")
        @Size(max = 255, message = "El motivo no puede tener más de 255 caracteres")
        String motivo,
        String autorizadorEmail,
        String autorizadorPassword
) {
}
