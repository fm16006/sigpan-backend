package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/** HU-65: lote con existencia. */
public record LoteResponse(
        Integer id,
        Integer materiaPrimaId,
        String materiaPrima,
        String unidad,
        String numero,
        LocalDate fechaVencimiento,
        Long diasRestantes,
        BigDecimal cantidadInicial,
        BigDecimal cantidad
) {
}
