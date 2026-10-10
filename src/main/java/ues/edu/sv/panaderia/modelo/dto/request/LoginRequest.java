package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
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
public class LoginRequest {

    @NotBlank(message = "El correo es obligatorio.")
    @Email(message = "Ingresa un correo valido.")
    private String email;

    @NotBlank(message = "La contrasena es obligatoria.")
    private String password;
}
