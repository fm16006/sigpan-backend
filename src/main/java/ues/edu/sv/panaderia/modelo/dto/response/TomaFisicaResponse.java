package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** HU-54: hoja de conteo con la diferencia contra el saldo. */
public record TomaFisicaResponse(
        Integer id,
        LocalDateTime fecha,
        LocalDateTime fechaCierre,
        String estado,
        String usuario,
        String observacion,
        int contados,
        BigDecimal valorDiferencia,
        List<Linea> lineas
) {

    public record Linea(
            Integer id,
            Integer materiaPrimaId,
            String materiaPrima,
            String unidad,
            BigDecimal saldoSistema,
            BigDecimal contado,
            BigDecimal diferencia,
            BigDecimal costoUnitario,
            BigDecimal valorDiferencia
    ) {
    }
}
