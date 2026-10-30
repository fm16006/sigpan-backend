package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** HU-53: como va el dia. */
public record TableroResponse(
        LocalDate fecha,
        List<Canal> ventasPorCanal,
        BigDecimal totalDia,
        List<MasVendidoResponse> masVendidos,
        List<AlertaReordenResponse> alertasReorden,
        Map<String, Long> pedidosPorEstado,
        int lotesPorVencer
) {

    public record Canal(String canal, int ventas, BigDecimal total) {
    }
}
