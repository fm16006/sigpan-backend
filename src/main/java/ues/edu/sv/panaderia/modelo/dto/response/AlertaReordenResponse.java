package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;

/** HU-13: insumo en o bajo su punto de reorden, con la compra sugerida. */
public record AlertaReordenResponse(
        Integer materiaPrimaId,
        String materiaPrima,
        String unidad,
        BigDecimal existencia,
        BigDecimal stockMinimo,
        BigDecimal puntoReorden,
        BigDecimal sugerido,
        boolean critico
) {
}
