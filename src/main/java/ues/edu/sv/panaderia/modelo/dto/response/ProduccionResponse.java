package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProduccionResponse {

    private Integer id;

    private Integer productoId;

    private String producto;

    private Integer formulaId;

    private String formula;

    private Integer sucursalId;

    private String sucursal;

    private Integer cantidad;

    private String estado;

    private LocalDateTime fecha;

    private String comentario;

    private LocalDate fechaPlanificada;
}
