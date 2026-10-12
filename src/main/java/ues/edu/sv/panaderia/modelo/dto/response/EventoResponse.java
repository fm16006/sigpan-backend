
package ues.edu.sv.panaderia.modelo.dto.response;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class EventoResponse {

    private Integer id;
    private String titulo;
    private String descripcion;
    private boolean estado;
}
