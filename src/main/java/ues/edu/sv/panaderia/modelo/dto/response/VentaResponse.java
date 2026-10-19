package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaResponse {

    private Integer id;

    private Integer usuarioId;

    private String usuario;

    private Integer sucursalId;

    private String sucursal;

    /** Nulo en los pedidos en linea. */
    private Integer cajaId;

    private String caja;

    private String tipo;

    private String estado;

    private LocalDateTime fecha;

    private BigDecimal subtotal;

    private BigDecimal descuento;

    private BigDecimal total;

    private List<VentaDetalleResponse> detalles;
}
