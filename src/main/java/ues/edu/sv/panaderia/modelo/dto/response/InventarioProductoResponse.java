package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioProductoResponse {

    private Integer id;

    private Integer productoId;

    private String producto;

    private BigDecimal cantidad;

    private BigDecimal cantidadMinima;

    private LocalDateTime fechaActualizacion;
}
