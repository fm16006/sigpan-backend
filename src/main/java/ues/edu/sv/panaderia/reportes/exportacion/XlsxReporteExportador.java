package ues.edu.sv.panaderia.reportes.exportacion;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.reportes.FormateadorValores;
import ues.edu.sv.panaderia.reportes.modelo.Alineacion;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametroAplicado;
import ues.edu.sv.panaderia.reportes.modelo.ResultadoReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Genera la hoja de calculo (.xlsx) con Apache POI en modo streaming ({@link SXSSFWorkbook}): las filas se
 * escriben a medida que se recorren y solo una ventana pequeña vive en memoria. Los montos y numeros van como
 * valores numericos con formato (no como texto), las fechas como fecha, y el encabezado queda inmovilizado.
 *
 * <p>El ancho de columna se calcula por el largo del texto formateado en vez de {@code autoSizeColumn}, que
 * necesita fuentes del sistema (AWT) y falla en servidores sin ellas.</p>
 */
@Component
public class XlsxReporteExportador {

    public static final String FORMATO_MONEDA = "$#,##0.00";
    public static final String FORMATO_ENTERO = "#,##0";
    public static final String FORMATO_DECIMAL = "#,##0.00";
    public static final String FORMATO_CANTIDAD = "#,##0.000";
    public static final String FORMATO_COSTO = "$#,##0.0000";
    public static final String FORMATO_PORCENTAJE = "#,##0.00\" %\"";
    public static final String FORMATO_FECHA = "dd/mm/yyyy";
    public static final String FORMATO_FECHA_HORA = "dd/mm/yyyy hh:mm:ss";

    private static final int MAX_CARACTERES_ANCHO = 60;
    private static final int MIN_CARACTERES_ANCHO = 8;

    public byte[] exportar(ResultadoReporte resultado) {

        DefinicionReporte definicion = resultado.definicion();
        List<ColumnaReporte> columnas = definicion.columnas();

        SXSSFWorkbook libro = new SXSSFWorkbook(100);
        try {
            Sheet hoja = libro.createSheet(nombreHoja(definicion));

            Estilos estilos = new Estilos(libro, columnas);
            int[] anchos = new int[columnas.size()];
            for (int i = 0; i < anchos.length; i++) {
                anchos[i] = MIN_CARACTERES_ANCHO;
            }

            int fila = 0;

            Row titulo = hoja.createRow(fila++);
            celdaTexto(titulo, 0, definicion.codigo() + " · " + definicion.nombre(), estilos.titulo);
            for (ParametroAplicado parametro : resultado.metadatos().parametros()) {
                Row linea = hoja.createRow(fila++);
                celdaTexto(linea, 0, parametro.etiqueta() + ":", estilos.etiqueta);
                celdaTexto(linea, 1, parametro.valor(), estilos.normal);
            }
            Row generado = hoja.createRow(fila++);
            celdaTexto(generado, 0, "Generado:", estilos.etiqueta);
            celdaTexto(generado, 1, resultado.metadatos().generadoEn().format(FormateadorValores.FECHA_HORA)
                    + " por " + resultado.metadatos().generadoPor(), estilos.normal);
            fila++;

            int filaEncabezado = fila;
            Row encabezado = hoja.createRow(fila++);
            for (int i = 0; i < columnas.size(); i++) {
                celdaTexto(encabezado, i, columnas.get(i).titulo(), estilos.encabezado.get(columnas.get(i).alineacion()));
                anchos[i] = Math.max(anchos[i], columnas.get(i).titulo().length() + 2);
            }

            for (Map<String, Object> datos : resultado.filas()) {
                Row fila1 = hoja.createRow(fila++);
                escribirFila(fila1, columnas, datos, estilos.datos, anchos);
            }

            if (resultado.totales() != null) {
                Row totales = hoja.createRow(fila++);
                escribirFila(totales, columnas, resultado.totales(), estilos.totales, anchos);
            }

            // Encabezado inmovilizado y filtros sobre los encabezados.
            hoja.createFreezePane(0, filaEncabezado + 1);
            if (!resultado.filas().isEmpty()) {
                hoja.setAutoFilter(new CellRangeAddress(filaEncabezado, filaEncabezado + resultado.filas().size(), 0,
                        columnas.size() - 1));
            }
            for (int i = 0; i < anchos.length; i++) {
                hoja.setColumnWidth(i, Math.min(anchos[i], MAX_CARACTERES_ANCHO) * 256 + 512);
            }
            hoja.getPrintSetup().setLandscape(columnas.size() > PlantillaPdfGenerica.COLUMNAS_VERTICAL);
            hoja.getPrintSetup().setPaperSize(org.apache.poi.ss.usermodel.PrintSetup.LETTER_PAPERSIZE);
            hoja.setFitToPage(true);
            hoja.getPrintSetup().setFitHeight((short) 0);

            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar la hoja de cálculo del reporte " + definicion.codigo(), e);
        } finally {
            libro.dispose();
            try {
                libro.close();
            } catch (IOException ignorado) {
                // nada que hacer: el archivo temporal ya se elimino con dispose()
            }
        }
    }

    private void escribirFila(Row fila, List<ColumnaReporte> columnas, Map<String, Object> datos,
                              Map<TipoColumna, CellStyle> estilos, int[] anchos) {
        for (int i = 0; i < columnas.size(); i++) {
            ColumnaReporte columna = columnas.get(i);
            Object valor = datos.get(columna.clave());
            Cell celda = fila.createCell(i);
            celda.setCellStyle(estilos.get(columna.tipo()));
            if (valor == null) {
                celda.setBlank();
                continue;
            }
            switch (columna.tipo()) {
                case TEXTO -> celda.setCellValue(valor.toString());
                case ENTERO -> celda.setCellValue(((Number) valor).longValue());
                case DECIMAL, CANTIDAD, MONEDA, PORCENTAJE, COSTO -> celda.setCellValue(aDecimal(valor).doubleValue());
                case FECHA -> {
                    if (valor instanceof LocalDate fecha) {
                        celda.setCellValue(fecha);
                    } else {
                        celda.setCellValue(valor.toString());
                    }
                }
                case FECHA_HORA -> {
                    if (valor instanceof LocalDateTime fecha) {
                        celda.setCellValue(fecha);
                    } else {
                        celda.setCellValue(valor.toString());
                    }
                }
            }
            anchos[i] = Math.max(anchos[i], FormateadorValores.formatear(columna.tipo(), valor).length() + 1);
        }
    }

    private static BigDecimal aDecimal(Object valor) {
        return valor instanceof BigDecimal decimal ? decimal : new BigDecimal(valor.toString());
    }

    private static void celdaTexto(Row fila, int columna, String texto, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        celda.setCellValue(texto);
        celda.setCellStyle(estilo);
    }

    /** Excel limita el nombre de hoja a 31 caracteres y prohibe ciertos signos. */
    private static String nombreHoja(DefinicionReporte definicion) {
        String nombre = (definicion.codigo() + " " + definicion.nombre()).replaceAll("[\\\\/?*\\[\\]:]", "");
        return nombre.length() > 31 ? nombre.substring(0, 31) : nombre;
    }

    private static final class Estilos {

        final CellStyle titulo;
        final CellStyle etiqueta;
        final CellStyle normal;
        final Map<Alineacion, CellStyle> encabezado = new EnumMap<>(Alineacion.class);
        final Map<TipoColumna, CellStyle> datos = new EnumMap<>(TipoColumna.class);
        final Map<TipoColumna, CellStyle> totales = new EnumMap<>(TipoColumna.class);

        Estilos(SXSSFWorkbook libro, List<ColumnaReporte> columnas) {

            Font negrita = libro.createFont();
            negrita.setBold(true);
            Font grande = libro.createFont();
            grande.setBold(true);
            grande.setFontHeightInPoints((short) 14);
            Font blanca = libro.createFont();
            blanca.setBold(true);
            blanca.setColor(IndexedColors.WHITE.getIndex());

            titulo = libro.createCellStyle();
            titulo.setFont(grande);
            etiqueta = libro.createCellStyle();
            etiqueta.setFont(negrita);
            normal = libro.createCellStyle();

            for (Alineacion alineacion : Alineacion.values()) {
                CellStyle estilo = libro.createCellStyle();
                estilo.setFont(blanca);
                estilo.setFillForegroundColor(IndexedColors.BROWN.getIndex());
                estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                estilo.setAlignment(horizontal(alineacion));
                estilo.setWrapText(true);
                encabezado.put(alineacion, estilo);
            }

            for (ColumnaReporte columna : columnas) {
                datos.computeIfAbsent(columna.tipo(), tipo -> estiloDatos(libro, tipo, columna.alineacion(), null));
                totales.computeIfAbsent(columna.tipo(), tipo -> estiloDatos(libro, tipo, columna.alineacion(), negrita));
            }
        }

        private static CellStyle estiloDatos(SXSSFWorkbook libro, TipoColumna tipo, Alineacion alineacion, Font fuente) {
            CellStyle estilo = libro.createCellStyle();
            estilo.setDataFormat(libro.createDataFormat().getFormat(formato(tipo)));
            estilo.setAlignment(horizontal(alineacion));
            if (fuente != null) {
                estilo.setFont(fuente);
                estilo.setBorderTop(BorderStyle.THIN);
                estilo.setFillForegroundColor(IndexedColors.TAN.getIndex());
                estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            return estilo;
        }

        private static String formato(TipoColumna tipo) {
            return switch (tipo) {
                case TEXTO -> "@";
                case ENTERO -> FORMATO_ENTERO;
                case DECIMAL -> FORMATO_DECIMAL;
                case CANTIDAD -> FORMATO_CANTIDAD;
                case MONEDA -> FORMATO_MONEDA;
                case COSTO -> FORMATO_COSTO;
                case PORCENTAJE -> FORMATO_PORCENTAJE;
                case FECHA -> FORMATO_FECHA;
                case FECHA_HORA -> FORMATO_FECHA_HORA;
            };
        }

        private static HorizontalAlignment horizontal(Alineacion alineacion) {
            return switch (alineacion) {
                case IZQUIERDA -> HorizontalAlignment.LEFT;
                case CENTRO -> HorizontalAlignment.CENTER;
                case DERECHA -> HorizontalAlignment.RIGHT;
            };
        }
    }
}
