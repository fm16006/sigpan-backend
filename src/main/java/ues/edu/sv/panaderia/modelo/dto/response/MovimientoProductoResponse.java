package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoProductoResponse {

    private Integer id;

    private Integer inventarioId;

    private Integer productoId;

    private String producto;

    private Integer sucursalId;

    private String sucursal;

    private String tipo;

    private BigDecimal cantidad;

    private LocalDateTime fecha;

    private String motivo;

    private String documento;

    private  BigDecimal costoInicial;

    private  BigDecimal costoFinal;
}
