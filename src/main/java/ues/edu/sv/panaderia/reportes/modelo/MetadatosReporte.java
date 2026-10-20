package ues.edu.sv.panaderia.reportes.modelo;

import java.time.LocalDateTime;
import java.util.List;

/** Con que parametros, cuando y quien generó el reporte. */
public record MetadatosReporte(
        List<ParametroAplicado> parametros,
        LocalDateTime generadoEn,
        String generadoPor
) {
}
