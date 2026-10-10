package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Registro publico. No incluye rolId: el rol lo fija el servidor, porque si
 * viniera del cliente cualquiera podria darse de alta como administrador.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegistroRequest {

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(min = 3, max = 150, message = "El nombre debe tener entre 3 y 150 caracteres.")
    private String nombre;

    @NotBlank(message = "El correo es obligatorio.")
    @Email(message = "Ingresa un correo valido.")
    @Size(max = 150)
    private String email;

    @NotBlank(message = "La contrasena es obligatoria.")
    @Size(min = 8, max = 72, message = "La contrasena debe tener al menos 8 caracteres.")
    private String password;

    @Size(max = 30)
    private String telefono;
}
