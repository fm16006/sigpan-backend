package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.time.LocalDateTime;

/** HU-68: un cambio de cajero dentro de un turno. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CambioCajeroResponse {

    private String anterior;

    private String nuevo;

    private String realizadoPor;

    private LocalDateTime fecha;

    private String nota;
}
