package ues.edu.sv.panaderia.reportes.modelo;

/**
 * Una columna del resultado. {@code peso} es el ancho relativo en el PDF y la hoja de calculo
 * (si es 0 se toma el del tipo). {@code alineacion} nula significa la del tipo.
 */
public record ColumnaReporte(String clave, String titulo, TipoColumna tipo, Alineacion alineacion, int peso) {

    public ColumnaReporte {
        alineacion = alineacion == null ? tipo.alineacionPorDefecto() : alineacion;
        peso = peso <= 0 ? tipo.pesoPorDefecto() : peso;
    }

    public static ColumnaReporte de(String clave, String titulo, TipoColumna tipo) {
        return new ColumnaReporte(clave, titulo, tipo, null, 0);
    }

    public static ColumnaReporte de(String clave, String titulo, TipoColumna tipo, int peso) {
        return new ColumnaReporte(clave, titulo, tipo, null, peso);
    }
}
