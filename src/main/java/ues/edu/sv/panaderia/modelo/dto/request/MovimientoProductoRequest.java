package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoProductoRequest {

    private Integer inventarioId;

    private String tipo;

    private BigDecimal cantidad;

    private String motivo;

    private  BigDecimal costoInicial;

}
