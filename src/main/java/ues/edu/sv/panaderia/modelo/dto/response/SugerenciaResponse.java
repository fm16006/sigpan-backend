package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;

/** HU-33: cuanto falta para el siguiente tramo o para completar un combo. */
public record SugerenciaResponse(String tipo, String regla, Integer productoId, String producto, int faltan,
                                 BigDecimal precio, String mensaje) {
}
