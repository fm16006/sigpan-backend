package ues.edu.sv.panaderia.modelo.dto.response;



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
public class UsuarioResponse {

    private Integer id;

    private String nombre;

    private String email;

    private String telefono;

    private Integer rolId;

    private String rol;

    private Boolean activo;

    /** Nulo para los clientes. */
    private Integer sucursalId;

    private String sucursal;
}

