package ues.edu.sv.panaderia.reportes.modelo;

import java.util.List;
import java.util.Map;

/** Resultado completo de un reporte (todas las filas). La pantalla lo pagina; PDF y XLSX lo usan completo. */
public record ResultadoReporte(
        DefinicionReporte definicion,
        List<Map<String, Object>> filas,
        Map<String, Object> totales,
        MetadatosReporte metadatos,
        String sufijoArchivo
) {
}
