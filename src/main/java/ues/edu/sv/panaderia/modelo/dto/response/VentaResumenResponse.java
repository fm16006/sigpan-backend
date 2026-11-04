package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * HU-69: una fila del historial de ventas y pedidos, sin lineas. El detalle completo sale de
 * {@code GET /ventas/{id}/consulta}.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaResumenResponse {

    private Integer id;

    private String tipo;

    private String estado;

    private LocalDateTime fecha;

    private BigDecimal total;

    private String metodoPago;

    private Integer cajaId;

    private String caja;

    private Integer turnoId;

    /** Quien cobro: solo en las ventas de mostrador. */
    private String cajero;

    /** A nombre de quien: solo en pedidos en linea y encargos. */
    private String cliente;

    private String modalidad;

    private Boolean encargo;

    private String numeroControl;
}
