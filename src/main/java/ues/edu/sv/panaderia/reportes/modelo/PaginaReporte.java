package ues.edu.sv.panaderia.reportes.modelo;

import java.util.List;
import java.util.Map;

/** Respuesta JSON de un reporte: una pagina de filas, los totales de TODO el resultado y los metadatos. */
public record PaginaReporte(
        String codigo,
        String nombre,
        List<ColumnaReporte> columnas,
        List<Map<String, Object>> filas,
        Map<String, Object> totales,
        MetadatosReporte metadatos,
        Paginacion paginacion
) {

    public record Paginacion(int pagina, int tamano, int totalFilas, int totalPaginas) {
    }
}
