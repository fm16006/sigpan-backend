package ues.edu.sv.panaderia.reportes.modelo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import ues.edu.sv.panaderia.config.Roles;

import java.util.List;

/**
 * Contrato de un reporte: lo que el cliente necesita para armar el formulario y lo que el motor necesita
 * para validar, consultar, autorizar y exportar.
 *
 * @param descripcion     la decision de negocio que habilita (columna "Decision que habilita" de la vision)
 * @param slug            nombre corto para el archivo exportado (ventas-globales)
 * @param roles           roles que pueden generarlo
 * @param exponeCostos    true si muestra costos o margenes: el CAJERO nunca los ve (HU-03)
 * @param plantillaPropia ruta en el classpath de una .jrxml propia para el PDF; nula usa la plantilla generica
 */
public record DefinicionReporte(
        String codigo,
        String nombre,
        String slug,
        CategoriaReporte categoria,
        String descripcion,
        List<ParametroReporte> parametros,
        List<ColumnaReporte> columnas,
        List<String> roles,
        boolean exponeCostos,
        @JsonIgnore String plantillaPropia
) {

    public DefinicionReporte {
        parametros = List.copyOf(parametros);
        columnas = List.copyOf(columnas);
        roles = List.copyOf(roles);
        if (exponeCostos && roles.contains(Roles.CAJERO)) {
            throw new IllegalArgumentException(
                    "El reporte " + codigo + " muestra costos o margenes y no puede abrirse al CAJERO (HU-03).");
        }
    }

    public boolean permiteA(String rol) {
        return rol != null && roles.contains(rol) && !(exponeCostos && Roles.CAJERO.equals(rol));
    }
}
