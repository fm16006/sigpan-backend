package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/** Alta o cambio de nombre de una caja de la sucursal. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CajaRequest {

    @NotBlank(message = "El nombre de la caja es obligatorio.")
    @Size(max = 100, message = "El nombre admite hasta 100 caracteres.")
    private String nombre;
}
