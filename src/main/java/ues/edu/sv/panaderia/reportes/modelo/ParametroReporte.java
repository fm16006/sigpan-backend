package ues.edu.sv.panaderia.reportes.modelo;

import java.util.List;

/**
 * Un parametro del reporte. Para {@link TipoParametro#RANGO_FECHAS} la clave de la fecha inicial es
 * {@code clave} y la de la final es {@code claveHasta}; sus valores por defecto son
 * {@code valorPorDefecto} y {@code hastaPorDefecto}. Los valores por defecto viajan como texto
 * (fechas en AAAA-MM-DD) y el servidor los aplica cuando el parametro no llega.
 * {@code textoSinFiltro} es lo que se muestra cuando una lista opcional queda sin elegir
 * ("Todos", "Todas las sucursales"); concuerda con el genero de la etiqueta.
 */
public record ParametroReporte(
        String clave,
        String claveHasta,
        String etiqueta,
        String ayuda,
        TipoParametro tipo,
        boolean obligatorio,
        String valorPorDefecto,
        String hastaPorDefecto,
        List<OpcionParametro> opciones,
        Integer minimo,
        Integer maximo,
        String textoSinFiltro
) {

    public ParametroReporte {
        opciones = opciones == null ? List.of() : List.copyOf(opciones);
        textoSinFiltro = textoSinFiltro == null || textoSinFiltro.isBlank() ? "Todos" : textoSinFiltro;
    }

    public static ParametroReporte rangoFechas(String claveDesde, String claveHasta, String etiqueta,
                                               String desdePorDefecto, String hastaPorDefecto) {
        return new ParametroReporte(claveDesde, claveHasta, etiqueta, null, TipoParametro.RANGO_FECHAS,
                true, desdePorDefecto, hastaPorDefecto, null, null, null, null);
    }

    public static ParametroReporte fecha(String clave, String etiqueta, boolean obligatorio, String porDefecto) {
        return new ParametroReporte(clave, null, etiqueta, null, TipoParametro.FECHA, obligatorio,
                porDefecto, null, null, null, null, null);
    }

    public static ParametroReporte lista(String clave, String etiqueta, boolean obligatorio, String porDefecto,
                                         List<OpcionParametro> opciones) {
        return new ParametroReporte(clave, null, etiqueta, null, TipoParametro.LISTA, obligatorio,
                porDefecto, null, opciones, null, null, null);
    }

    public static ParametroReporte entero(String clave, String etiqueta, boolean obligatorio, String porDefecto,
                                          Integer minimo, Integer maximo) {
        return new ParametroReporte(clave, null, etiqueta, null, TipoParametro.ENTERO, obligatorio,
                porDefecto, null, null, minimo, maximo, null);
    }

    public static ParametroReporte booleano(String clave, String etiqueta, String porDefecto) {
        return new ParametroReporte(clave, null, etiqueta, null, TipoParametro.BOOLEANO, false,
                porDefecto, null, null, null, null, null);
    }

    public ParametroReporte conAyuda(String nuevaAyuda) {
        return new ParametroReporte(clave, claveHasta, etiqueta, nuevaAyuda, tipo, obligatorio, valorPorDefecto,
                hastaPorDefecto, opciones, minimo, maximo, textoSinFiltro);
    }

    /** Texto de la lista opcional sin elegir, p. ej. "Todas" para "Sucursal". */
    public ParametroReporte sinFiltro(String texto) {
        return new ParametroReporte(clave, claveHasta, etiqueta, ayuda, tipo, obligatorio, valorPorDefecto,
                hastaPorDefecto, opciones, minimo, maximo, texto);
    }
}
