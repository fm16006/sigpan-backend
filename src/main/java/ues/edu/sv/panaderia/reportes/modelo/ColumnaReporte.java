package ues.edu.sv.panaderia.reportes.modelo;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Una columna del resultado. {@code peso} es el ancho relativo en el PDF y la hoja de calculo
 * (si es 0 se toma el del tipo). {@code alineacion} nula significa la del tipo.
 * {@code maxCaracteresPdf} (0 = sin limite) recorta con "…" el texto de la celda SOLO en el PDF, para que un
 * valor muy largo no desborde la pagina; la pantalla y la hoja de calculo conservan el valor completo.
 */
public record ColumnaReporte(String clave, String titulo, TipoColumna tipo, Alineacion alineacion, int peso,
                             @JsonIgnore int maxCaracteresPdf) {

    public ColumnaReporte {
        alineacion = alineacion == null ? tipo.alineacionPorDefecto() : alineacion;
        peso = peso <= 0 ? tipo.pesoPorDefecto() : peso;
        maxCaracteresPdf = Math.max(maxCaracteresPdf, 0);
    }

    public ColumnaReporte(String clave, String titulo, TipoColumna tipo, Alineacion alineacion, int peso) {
        this(clave, titulo, tipo, alineacion, peso, 0);
    }

    public static ColumnaReporte de(String clave, String titulo, TipoColumna tipo) {
        return new ColumnaReporte(clave, titulo, tipo, null, 0);
    }

    public static ColumnaReporte de(String clave, String titulo, TipoColumna tipo, int peso) {
        return new ColumnaReporte(clave, titulo, tipo, null, peso);
    }

    /** La misma columna, con el texto recortado a {@code maximo} caracteres (con "…") solo en el PDF. */
    public ColumnaReporte recortadaEnPdf(int maximo) {
        return new ColumnaReporte(clave, titulo, tipo, alineacion, peso, maximo);
    }
}
