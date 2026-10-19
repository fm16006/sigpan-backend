package ues.edu.sv.panaderia.modelo.dto.request;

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
public class CajaRequest {

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(max = 100, message = "El nombre admite hasta 100 caracteres.")
    private String nombre;

    @NotBlank(message = "El codigo es obligatorio.")
    @Size(min = 2, max = 20, message = "El codigo debe tener entre 2 y 20 caracteres.")
    @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "El codigo solo admite letras, numeros, guion y guion bajo.")
    private String codigo;

    /** Solo se usa al editar; si viene nulo no cambia el estado. */
    private Boolean activo;
}
