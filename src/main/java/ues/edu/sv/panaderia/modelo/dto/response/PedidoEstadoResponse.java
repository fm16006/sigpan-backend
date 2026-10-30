package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PedidoEstadoResponse {

    private Integer id;

    private Integer ventaId;

    private String estado;

    private LocalDateTime fecha;

    private String comentario;

    /** Quien hizo el cambio; nulo en la consulta publica. */
    private String usuario;
}
