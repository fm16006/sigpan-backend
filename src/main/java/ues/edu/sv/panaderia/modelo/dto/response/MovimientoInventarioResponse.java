package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoInventarioResponse {

    private Integer id;

    private Integer inventarioId;

    private Integer materiaPrimaId;

    private String materiaPrima;

    private String tipo;

    private BigDecimal cantidad;

    private LocalDateTime fecha;

    private String motivo;

    private String documento;

    private  BigDecimal costoInicial;

    private  BigDecimal costoFinal;
    private String clase;
    private String lotes;
    private Integer usuarioId;
}
