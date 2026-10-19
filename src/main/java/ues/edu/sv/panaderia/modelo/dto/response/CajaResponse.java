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
public class CajaResponse {

    private Integer id;

    private Integer sucursalId;

    private String nombre;

    private String codigo;

    private Boolean activo;
}
