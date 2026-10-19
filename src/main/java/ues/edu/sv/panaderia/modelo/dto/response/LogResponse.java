package ues.edu.sv.panaderia.modelo.dto.response;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LogResponse {

    private Integer id;

    private Integer eventoId;

    private String eventoTitulo;

    private Integer usuarioId;

    private String mensaje;

    private LocalDateTime fecha;

    /** Estado previo del dato modificado (JSON), o null si no aplica. */
    private String valorAnterior;

    /** Estado nuevo del dato (JSON), o null si no aplica. */
    private String valorPosterior;
}
