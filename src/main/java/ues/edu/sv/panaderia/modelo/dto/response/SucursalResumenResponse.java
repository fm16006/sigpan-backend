package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Sucursal en su forma mínima, para elegirla en pantallas de inventario (sin cajas ni usuarios). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SucursalResumenResponse {

    private Integer id;

    private String nombre;

    private String codigo;

    private Boolean activo;
}
