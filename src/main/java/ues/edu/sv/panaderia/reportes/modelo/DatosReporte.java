package ues.edu.sv.panaderia.reportes.modelo;

import java.util.List;
import java.util.Map;

/**
 * Lo que devuelve la consulta de un reporte: filas (clave de columna -> valor) y fila de totales.
 * Los valores son String, Long/Integer, BigDecimal o LocalDate segun el tipo de la columna.
 * Es la unica fuente de las tres salidas (pantalla, PDF y hoja de calculo).
 */
public record DatosReporte(List<Map<String, Object>> filas, Map<String, Object> totales) {

    public DatosReporte {
        filas = List.copyOf(filas);
        totales = totales == null ? null : Map.copyOf(totales);
    }
}
