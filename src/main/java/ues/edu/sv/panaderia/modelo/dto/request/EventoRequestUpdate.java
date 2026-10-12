package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
public class EventoRequestUpdate {

    @NotBlank
    @Size(max = 150)
    private String titulo;

    @Size(max = 1000)
    private String descripcion;

    @NotNull
    private boolean estado;
}
