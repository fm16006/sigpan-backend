
package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LogRequest {

    @NotNull(message = "El evento es obligatorio")
    @Positive(message = "El ID del evento debe ser positivo")
    private Integer eventoId;

    @NotNull(message = "El usuario es obligatorio")
    @Positive(message = "El ID del usuario debe ser positivo")
    private Integer usuarioId;

    @NotBlank(message = "El mensaje es obligatorio")
    @Size(max = 1000, message = "El mensaje no puede superar los 1000 caracteres")
    private String mensaje;

    @NotBlank(message = "resultado de la operacion")
    @Size(max = 1000, message = "El mensaje no puede superar los 1000 caracteres")
    private String valor;
}
