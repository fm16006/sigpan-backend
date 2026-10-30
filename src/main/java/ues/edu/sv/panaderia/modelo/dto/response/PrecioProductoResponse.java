package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** HU-06: tramo de la linea de tiempo de precios. */
public record PrecioProductoResponse(Integer id, BigDecimal precio, LocalDateTime vigenteDesde,
                                     LocalDateTime vigenteHasta, boolean vigente, String usuario) {
}
