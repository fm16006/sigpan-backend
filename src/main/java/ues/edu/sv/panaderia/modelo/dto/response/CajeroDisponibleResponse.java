package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

/** HU-68: personal que puede recibir una caja (activo y sin otro turno abierto). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CajeroDisponibleResponse {

    private Integer id;

    private String nombre;

    private String rol;
}
