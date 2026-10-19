package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProveedorRequest {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 150, message = "El nombre no puede tener más de 150 caracteres")
    private String nombre;

    @NotBlank(message = "El nombre del contacto es obligatorio")
    @Size(max = 150, message = "El contacto no puede tener más de 150 caracteres")
    private String contacto;

    @NotBlank(message = "El teléfono es obligatorio")
    @Size(max = 30, message = "El teléfono no puede tener más de 30 caracteres")
    private String telefono;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no es válido")
    @Size(max = 150, message = "El correo no puede tener más de 150 caracteres")
    private String email;

    @Size(max = 30, message = "El NIT no puede tener más de 30 caracteres")
    private String nit;

    /** Opcional: al crear se asume activo; al actualizar, si falta se conserva. */
    private Boolean activo;
}
