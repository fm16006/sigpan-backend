package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.time.LocalDateTime;

/** HU-68: una caja activa y, si esta ocupada, quien tiene el turno abierto. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EstadoCajaResponse {

    private Integer cajaId;

    private String caja;

    private String codigo;

    private boolean ocupada;

    private Integer turnoId;

    private Integer usuarioId;

    private String usuario;

    private LocalDateTime apertura;

    /** Resumen del turno abierto con sus montos; solo para administracion y auditoria. */
    private TurnoCajaResponse turno;
}
