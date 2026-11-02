package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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
public class UsuarioCreateRequest {

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(min = 3, max = 150, message = "El nombre debe tener entre 3 y 150 caracteres.")
    private String nombre;

    @NotBlank(message = "El correo es obligatorio.")
    @Email(message = "Ingresa un correo valido.")
    @Size(max = 150)
    private String email;

    @NotBlank(message = "La contrasena es obligatoria.")
    @Size(min = 8, max = 72, message = "La contrasena debe tener al menos 8 caracteres.")
    @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
            message = "La contrasena debe incluir mayuscula, minuscula y numero.")
    private String password;

    @Size(max = 30)
    private String telefono;

    private Integer rolId;
}
