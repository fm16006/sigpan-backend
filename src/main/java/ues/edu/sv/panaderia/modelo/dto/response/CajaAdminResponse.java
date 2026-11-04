package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

/** Caja vista por la administracion: activa o no, y si tiene un turno abierto, de quien. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CajaAdminResponse {

    private Integer id;

    private String nombre;

    private String codigo;

    private Boolean activo;

    private Boolean ocupada;

    private Integer turnoId;

    private String usuario;
}
