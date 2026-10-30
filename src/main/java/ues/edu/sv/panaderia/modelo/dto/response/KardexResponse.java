package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** HU-12: kardex valorado de un insumo con costo promedio ponderado. */
public record KardexResponse(
        Integer materiaPrimaId,
        String materiaPrima,
        String unidad,
        LocalDate desde,
        LocalDate hasta,
        BigDecimal saldoInicial,
        BigDecimal valorInicial,
        List<Fila> filas,
        BigDecimal saldoFinal,
        BigDecimal valorFinal
) {

    public record Fila(
            Integer id,
            LocalDateTime fecha,
            String tipo,
            String clase,
            String documento,
            String motivo,
            BigDecimal entrada,
            BigDecimal salida,
            BigDecimal saldo,
            BigDecimal costoUnitario,
            BigDecimal valor,
            String lotes,
            String usuario
    ) {
    }
}
