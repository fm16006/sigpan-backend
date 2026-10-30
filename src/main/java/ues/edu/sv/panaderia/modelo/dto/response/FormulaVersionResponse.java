package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** HU-17: version de una formula, para consultar y comparar. */
public record FormulaVersionResponse(
        Integer formulaId,
        Integer version,
        LocalDateTime vigenteDesde,
        LocalDateTime vigenteHasta,
        boolean vigente,
        String usuario,
        Contenido contenido
) {

    public record Contenido(String nombre, BigDecimal cantidadProduccion, BigDecimal porcentajeMerma,
                            List<Insumo> detalles) {
    }

    public record Insumo(Integer materiaPrimaId, String materiaPrima, BigDecimal cantidad, String unidadMedida) {
    }
}
