package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;

/** HU-44: lo que piden los pedidos confirmados del dia frente a lo que hay. */
public record SugerenciaProduccionResponse(
        Integer productoId,
        String producto,
        int pedidos,
        int unidades,
        int porProducir,
        BigDecimal existencia,
        int sugerido,
        Integer formulaId,
        BigDecimal rendimiento,
        Integer lotesSugeridos
) {
}
