package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProveedorResponse {

    private Integer id;

    private String nombre;

    private String contacto;

    private String telefono;

    private String email;

    private String nit;

    private Boolean activo;

    /** Cantidad de compras registradas a este proveedor. */
    private Long compras;

    private LocalDate ultimaCompra;
}
