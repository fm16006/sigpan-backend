package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CorteCajaResponse {

    private LocalDate fecha;

    private Integer cantidadVentas;

    private Integer productosVendidos;

    private BigDecimal total;

    /** Efectivo neto (recibido menos cambio). */
    private BigDecimal efectivo;

    private BigDecimal tarjeta;

    private List<VentaResponse> ventas;
}
