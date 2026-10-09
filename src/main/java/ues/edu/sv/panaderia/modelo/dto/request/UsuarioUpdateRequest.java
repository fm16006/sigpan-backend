package ues.edu.sv.panaderia.modelo.dto.request;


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
public class UsuarioUpdateRequest {

    private String nombre;

    private String email;

    private String telefono;

    private Integer rolId;

    private Boolean activo;
}

