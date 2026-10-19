package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SucursalResponse {

    private Integer id;

    private String nombre;

    private String codigo;

    private String direccion;

    private String telefono;

    private String horario;

    private Boolean activo;

    /** Usuarios activos asignados a la sucursal. */
    private Long cantidadUsuarios;

    /** Todas las cajas (en /sucursales/mi-sucursal, solo las activas). */
    private List<CajaResponse> cajas;
}
