package ues.edu.sv.panaderia.reportes.exportacion;

import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignConditionalStyle;
import net.sf.jasperreports.engine.design.JRDesignExpression;
import net.sf.jasperreports.engine.design.JRDesignField;
import net.sf.jasperreports.engine.design.JRDesignLine;
import net.sf.jasperreports.engine.design.JRDesignParameter;
import net.sf.jasperreports.engine.design.JRDesignSection;
import net.sf.jasperreports.engine.design.JRDesignStaticText;
import net.sf.jasperreports.engine.design.JRDesignStyle;
import net.sf.jasperreports.engine.design.JRDesignTextField;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.type.EvaluationTimeEnum;
import net.sf.jasperreports.engine.type.HorizontalTextAlignEnum;
import net.sf.jasperreports.engine.type.ModeEnum;
import net.sf.jasperreports.engine.type.OrientationEnum;
import net.sf.jasperreports.engine.type.PositionTypeEnum;
import net.sf.jasperreports.engine.type.StretchTypeEnum;
import net.sf.jasperreports.engine.type.TextAdjustEnum;
import net.sf.jasperreports.engine.type.VerticalTextAlignEnum;
import net.sf.jasperreports.engine.type.WhenNoDataTypeEnum;
import ues.edu.sv.panaderia.reportes.modelo.Alineacion;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.awt.Color;
import java.util.List;
import java.util.Map;

/**
 * Plantilla base generica del PDF: una sola definicion de diseño que sirve a todos los reportes porque se
 * arma con las columnas del contrato. Papel carta; horizontal cuando hay mas de {@value #COLUMNAS_VERTICAL}
 * columnas.
 *
 * <p>Contrato con los datos (el mismo que debe respetar una plantilla {@code .jrxml} propia): parametros
 * {@code EMPRESA_NOMBRE, EMPRESA_RAZON_SOCIAL, EMPRESA_NIT, CODIGO, TITULO, PARAMETROS, GENERADO,
 * CON_TOTALES, SIN_FILAS, TOTALES (Map)} y campos de texto {@code c0..cN} (ya formateados segun el tipo
 * de su columna), uno por columna del contrato.</p>
 */
final class PlantillaPdfGenerica {

    static final int COLUMNAS_VERTICAL = 7;

    private static final int ANCHO_CARTA = 612;
    private static final int ALTO_CARTA = 792;
    private static final int MARGEN = 36;

    private static final Color MARRON = new Color(0x6B, 0x44, 0x23);
    private static final Color CREMA = new Color(0xF7, 0xF1, 0xE8);
    private static final Color TOTALES = new Color(0xEA, 0xDF, 0xD0);
    private static final Color GRIS = new Color(0x55, 0x55, 0x55);
    private static final Color LINEA = new Color(0xCC, 0xC2, 0xB3);

    static final String FUENTE = "DejaVu Sans";

    /**
     * Ancho medio de un caracter de DejaVu Sans a 8 pt (negrita en encabezados, normal en datos), en puntos.
     * DejaVu es ancha: se estima por exceso para que una palabra o un numero nunca se parta.
     */
    static final float ANCHO_CARACTER_NEGRITA = 5.4f;
    static final float ANCHO_CARACTER = 4.9f;
    private static final int RELLENO = 8;
    private static final int ALTO_LINEA_ENCABEZADO = 10;
    /** Hasta dónde puede ceder espacio una columna de texto ancha para que las numéricas no partan su título. */
    private static final int TEXTO_ANCHO_CEDE = 140;
    /** Tamano de letra normal de la tabla y el minimo al que se reduce si las columnas no caben. */
    static final float TAMANO_TABLA = 8f;
    static final float TAMANO_TABLA_MINIMO = 6.5f;

    private PlantillaPdfGenerica() {
    }

    static boolean horizontal(List<ColumnaReporte> columnas) {
        return columnas.size() > COLUMNAS_VERTICAL;
    }

    static JasperDesign disenar(String nombre, List<ColumnaReporte> columnas) throws JRException {

        boolean horizontal = horizontal(columnas);
        int anchoPagina = horizontal ? ALTO_CARTA : ANCHO_CARTA;
        int altoPagina = horizontal ? ANCHO_CARTA : ALTO_CARTA;
        int anchoUtil = anchoPagina - 2 * MARGEN;

        JasperDesign diseno = new JasperDesign();
        diseno.setName(nombre);
        diseno.setOrientation(horizontal ? OrientationEnum.LANDSCAPE : OrientationEnum.PORTRAIT);
        diseno.setPageWidth(anchoPagina);
        diseno.setPageHeight(altoPagina);
        diseno.setColumnWidth(anchoUtil);
        diseno.setLeftMargin(MARGEN);
        diseno.setRightMargin(MARGEN);
        diseno.setTopMargin(MARGEN);
        diseno.setBottomMargin(MARGEN - 8);
        diseno.setWhenNoDataType(WhenNoDataTypeEnum.ALL_SECTIONS_NO_DETAIL);

        JRDesignStyle base = estilo("Base", false);
        base.setDefault(true);
        diseno.addStyle(base);

        // Filas con fondo alterno (franjas) para leer una fila de punta a punta.
        JRDesignStyle fila = estilo("Fila", false);
        fila.setMode(ModeEnum.OPAQUE);
        fila.setBackcolor(Color.WHITE);
        JRDesignConditionalStyle par = new JRDesignConditionalStyle();
        par.setBackcolor(CREMA);
        par.setConditionExpression(new JRDesignExpression("$V{REPORT_COUNT} % 2 == 0"));
        fila.addConditionalStyle(par);
        diseno.addStyle(fila);

        for (String p : List.of("EMPRESA_NOMBRE", "EMPRESA_RAZON_SOCIAL", "EMPRESA_NIT", "CODIGO", "TITULO",
                "PARAMETROS", "GENERADO")) {
            diseno.addParameter(parametro(p, String.class));
        }
        diseno.addParameter(parametro("CON_TOTALES", Boolean.class));
        diseno.addParameter(parametro("SIN_FILAS", Boolean.class));
        diseno.addParameter(parametro("TOTALES", Map.class));

        float tamano = tamanoTabla(columnas, anchoUtil);
        float escala = tamano / TAMANO_TABLA;
        int[] anchos = repartir(columnas, anchoUtil, escala);
        for (int i = 0; i < columnas.size(); i++) {
            JRDesignField campo = new JRDesignField();
            campo.setName("c" + i);
            campo.setValueClass(String.class);
            diseno.addField(campo);
        }

        diseno.setTitle(titulo(anchoUtil));
        diseno.setColumnHeader(encabezadoColumnas(columnas, anchos, lineasEncabezado(columnas, anchos, escala), tamano));
        ((JRDesignSection) diseno.getDetailSection()).addBand(detalle(columnas, anchos, tamano));
        diseno.setPageFooter(pie(anchoUtil));
        diseno.setSummary(resumen(columnas, anchos, anchoUtil, tamano));
        return diseno;
    }

    private static JRDesignBand titulo(int ancho) {

        JRDesignBand banda = new JRDesignBand();
        banda.setHeight(100);

        banda.addElement(texto("$P{EMPRESA_NOMBRE}", 0, 0, ancho, 24, 17, true, MARRON,
                HorizontalTextAlignEnum.LEFT, false));
        banda.addElement(texto("\"Razón social: \" + $P{EMPRESA_RAZON_SOCIAL} + \"     NIT: \" + $P{EMPRESA_NIT}",
                0, 25, ancho, 13, 8, false, GRIS, HorizontalTextAlignEnum.LEFT, false));

        JRDesignLine linea = new JRDesignLine();
        linea.setX(0);
        linea.setY(42);
        linea.setWidth(ancho);
        linea.setHeight(0);
        linea.setForecolor(MARRON);
        linea.getLinePen().setLineWidth(1.5f);
        banda.addElement(linea);

        banda.addElement(texto("$P{CODIGO} + \"  ·  \" + $P{TITULO}", 0, 50, ancho, 20, 13, true, Color.BLACK,
                HorizontalTextAlignEnum.LEFT, false));
        banda.addElement(texto("$P{PARAMETROS}", 0, 72, ancho, 12, 8, false, Color.BLACK,
                HorizontalTextAlignEnum.LEFT, true));
        JRDesignTextField generado = texto("$P{GENERADO}", 0, 86, ancho, 12, 8, false, GRIS,
                HorizontalTextAlignEnum.LEFT, true);
        generado.setPositionType(PositionTypeEnum.FLOAT);
        banda.addElement(generado);
        return banda;
    }

    private static JRDesignBand encabezadoColumnas(List<ColumnaReporte> columnas, int[] anchos, int lineas,
                                                   float tamano) {

        // La banda crece con el titulo que mas lineas necesita: un titulo largo nunca se recorta.
        int alto = Math.max(2, lineas) * Math.round(ALTO_LINEA_ENCABEZADO * tamano / TAMANO_TABLA) + 2;
        JRDesignBand banda = new JRDesignBand();
        banda.setHeight(alto + 4);
        int x = 0;
        for (int i = 0; i < columnas.size(); i++) {
            ColumnaReporte columna = columnas.get(i);
            JRDesignStaticText celda = new JRDesignStaticText();
            celda.setX(x);
            celda.setY(4);
            celda.setWidth(anchos[i]);
            celda.setHeight(alto);
            celda.setText(columna.titulo());
            celda.setMode(ModeEnum.OPAQUE);
            celda.setBackcolor(MARRON);
            celda.setForecolor(Color.WHITE);
            celda.setFontName(FUENTE);
            celda.setFontSize(tamano);
            celda.setBold(true);
            celda.setHorizontalTextAlign(alinear(columna.alineacion()));
            celda.setVerticalTextAlign(VerticalTextAlignEnum.MIDDLE);
            celda.getLineBox().setLeftPadding(4);
            celda.getLineBox().setRightPadding(4);
            banda.addElement(celda);
            x += anchos[i];
        }
        return banda;
    }

    private static JRDesignBand detalle(List<ColumnaReporte> columnas, int[] anchos, float tamano) {

        JRDesignBand banda = new JRDesignBand();
        banda.setHeight(17);
        int x = 0;
        for (int i = 0; i < columnas.size(); i++) {
            JRDesignTextField celda = texto("$F{c" + i + "}", x, 0, anchos[i], 17, tamano, false, Color.BLACK,
                    alinear(columnas.get(i).alineacion()), true);
            celda.setStyleNameReference("Fila");
            celda.setStretchType(StretchTypeEnum.ELEMENT_GROUP_HEIGHT);
            celda.setVerticalTextAlign(VerticalTextAlignEnum.MIDDLE);
            celda.getLineBox().getBottomPen().setLineWidth(0.25f);
            celda.getLineBox().getBottomPen().setLineColor(LINEA);
            banda.addElement(celda);
            x += anchos[i];
        }
        return banda;
    }

    private static JRDesignBand resumen(List<ColumnaReporte> columnas, int[] anchos, int ancho, float tamano) {

        JRDesignBand banda = new JRDesignBand();
        banda.setHeight(46);

        int x = 0;
        for (int i = 0; i < columnas.size(); i++) {
            JRDesignTextField celda = texto("((java.util.Map) $P{TOTALES}).get(\"c" + i + "\")", x, 0, anchos[i],
                    19, tamano, true, Color.BLACK, alinear(columnas.get(i).alineacion()), true);
            celda.setMode(ModeEnum.OPAQUE);
            celda.setBackcolor(TOTALES);
            celda.setVerticalTextAlign(VerticalTextAlignEnum.MIDDLE);
            celda.setStretchType(StretchTypeEnum.ELEMENT_GROUP_HEIGHT);
            celda.getLineBox().getTopPen().setLineWidth(1f);
            celda.getLineBox().getTopPen().setLineColor(MARRON);
            celda.setPrintWhenExpression(new JRDesignExpression("$P{CON_TOTALES}"));
            banda.addElement(celda);
            x += anchos[i];
        }

        JRDesignTextField vacio = texto("\"No hay registros para los parámetros seleccionados.\"", 0, 24, ancho, 16,
                9, false, GRIS, HorizontalTextAlignEnum.CENTER, false);
        vacio.setPrintWhenExpression(new JRDesignExpression("$P{SIN_FILAS}"));
        banda.addElement(vacio);
        return banda;
    }

    private static JRDesignBand pie(int ancho) {

        JRDesignBand banda = new JRDesignBand();
        banda.setHeight(24);

        JRDesignLine linea = new JRDesignLine();
        linea.setX(0);
        linea.setY(4);
        linea.setWidth(ancho);
        linea.setHeight(0);
        linea.setForecolor(LINEA);
        banda.addElement(linea);

        banda.addElement(texto("$P{EMPRESA_NOMBRE} + \"  ·  \" + $P{CODIGO}", 0, 8, ancho - 110, 12, 7, false, GRIS,
                HorizontalTextAlignEnum.LEFT, false));

        JRDesignTextField pagina = texto("\"Página \" + $V{PAGE_NUMBER} + \" de \"", ancho - 110, 8, 80, 12, 7,
                false, GRIS, HorizontalTextAlignEnum.RIGHT, false);
        pagina.getLineBox().setRightPadding(0);
        banda.addElement(pagina);

        JRDesignTextField total = texto("$V{PAGE_NUMBER}", ancho - 30, 8, 30, 12, 7, false, GRIS,
                HorizontalTextAlignEnum.LEFT, false);
        total.setEvaluationTime(EvaluationTimeEnum.REPORT);
        total.getLineBox().setLeftPadding(3);
        banda.addElement(total);
        return banda;
    }

    private static JRDesignTextField texto(String expresion, int x, int y, int ancho, int alto, float tamano,
                                           boolean negrita, Color color, HorizontalTextAlignEnum alineacion,
                                           boolean estirar) {

        JRDesignTextField campo = new JRDesignTextField();
        campo.setX(x);
        campo.setY(y);
        campo.setWidth(ancho);
        campo.setHeight(alto);
        campo.setExpression(new JRDesignExpression(expresion));
        campo.setBlankWhenNull(true);
        campo.setFontName(FUENTE);
        campo.setFontSize(tamano);
        campo.setBold(negrita);
        campo.setForecolor(color);
        campo.setHorizontalTextAlign(alineacion);
        campo.setTextAdjust(estirar ? TextAdjustEnum.STRETCH_HEIGHT : TextAdjustEnum.CUT_TEXT);
        campo.getLineBox().setLeftPadding(4);
        campo.getLineBox().setRightPadding(4);
        if (x == 0 && alineacion == HorizontalTextAlignEnum.LEFT && ancho > 200) {
            campo.getLineBox().setLeftPadding(0);
        }
        return campo;
    }

    private static JRDesignStyle estilo(String nombre, boolean negrita) {
        JRDesignStyle estilo = new JRDesignStyle();
        estilo.setName(nombre);
        estilo.setFontName(FUENTE);
        estilo.setFontSize(8f);
        estilo.setBold(negrita);
        // Identity-H + incrustada: viene del registro de la familia en jasperreports-fonts; se repite aqui
        // para que el PDF no dependa de ninguna fuente instalada en el servidor.
        estilo.setPdfEncoding("Identity-H");
        estilo.setPdfEmbedded(true);
        return estilo;
    }

    private static JRDesignParameter parametro(String nombre, Class<?> clase) {
        JRDesignParameter parametro = new JRDesignParameter();
        parametro.setName(nombre);
        parametro.setValueClass(clase);
        return parametro;
    }

    /**
     * Reparte el ancho util segun el peso de cada columna, pero ninguna queda mas angosta que su minimo
     * (la palabra mas larga de su titulo o un valor tipico de su tipo): el faltante se descuenta de las columnas
     * que tienen holgura, en proporcion a ella. La ultima absorbe el redondeo para cerrar exacto.
     */
    static int[] repartir(List<ColumnaReporte> columnas, int anchoUtil) {
        return repartir(columnas, anchoUtil, 1f);
    }

    static int[] repartir(List<ColumnaReporte> columnas, int anchoUtil, float escala) {
        int n = columnas.size();
        int pesoTotal = columnas.stream().mapToInt(ColumnaReporte::peso).sum();
        int[] minimos = new int[n];
        double[] anchos = new double[n];
        for (int i = 0; i < n; i++) {
            anchos[i] = (double) anchoUtil * columnas.get(i).peso() / pesoTotal;
            minimos[i] = anchoMinimo(columnas.get(i), escala);
            if (columnas.get(i).tipo() == TipoColumna.TEXTO) {
                // La plantilla no conoce el largo de los textos: una columna de texto angosta ("Tipo",
                // "Estado") ya viene dimensionada por su peso y no se achica; una ancha ("Nombre",
                // "Observaciones") cede espacio solo hasta TEXTO_ANCHO_CEDE.
                minimos[i] = (int) Math.ceil(Math.max(minimos[i], Math.min(anchos[i], TEXTO_ANCHO_CEDE)));
            }
        }
        // Unas pocas pasadas bastan: cada una sube las columnas cortas y reparte el costo entre las holgadas.
        for (int pasada = 0; pasada < n; pasada++) {
            double faltante = 0;
            double holgura = 0;
            for (int i = 0; i < n; i++) {
                if (anchos[i] < minimos[i]) {
                    faltante += minimos[i] - anchos[i];
                    anchos[i] = minimos[i];
                } else {
                    holgura += anchos[i] - minimos[i];
                }
            }
            if (faltante == 0 || holgura == 0) {
                break;
            }
            double proporcion = Math.min(1, faltante / holgura);
            for (int i = 0; i < n; i++) {
                if (anchos[i] > minimos[i]) {
                    anchos[i] -= (anchos[i] - minimos[i]) * proporcion;
                }
            }
        }
        double total = 0;
        for (double ancho : anchos) {
            total += ancho;
        }
        if (total > anchoUtil + 0.5) {
            // Ni con la letra minima caben los minimos: se vuelve al reparto por pesos antes que dejar una
            // columna con ancho negativo.
            for (int i = 0; i < n; i++) {
                anchos[i] = (double) anchoUtil * columnas.get(i).peso() / pesoTotal;
            }
        }
        int[] enteros = new int[n];
        int usado = 0;
        for (int i = 0; i < n; i++) {
            enteros[i] = i == n - 1 ? anchoUtil - usado : (int) Math.floor(anchos[i]);
            usado += enteros[i];
        }
        return enteros;
    }

    /**
     * Tamano de letra de la tabla: 8 pt si los minimos de las columnas caben en la hoja; si no, el que los hace
     * caber, nunca menos de {@link #TAMANO_TABLA_MINIMO} (en pasos de medio punto).
     */
    static float tamanoTabla(List<ColumnaReporte> columnas, int anchoUtil) {
        double suma = 0;
        for (ColumnaReporte columna : columnas) {
            int minimo = anchoMinimo(columna, 1f);
            if (columna.tipo() == TipoColumna.TEXTO) {
                int pesoTotal = columnas.stream().mapToInt(ColumnaReporte::peso).sum();
                double ponderado = (double) anchoUtil * columna.peso() / pesoTotal;
                minimo = (int) Math.ceil(Math.max(minimo, Math.min(ponderado, TEXTO_ANCHO_CEDE)));
            }
            suma += minimo;
        }
        if (suma <= anchoUtil) {
            return TAMANO_TABLA;
        }
        float justo = (float) (TAMANO_TABLA * anchoUtil / suma);
        return Math.max(TAMANO_TABLA_MINIMO, (float) Math.floor(justo * 2) / 2);
    }

    /** Lo minimo que necesita una columna para no partir la palabra mas larga del titulo ni un valor tipico. */
    static int anchoMinimo(ColumnaReporte columna) {
        return anchoMinimo(columna, 1f);
    }

    static int anchoMinimo(ColumnaReporte columna, float escala) {
        int palabra = 0;
        for (String p : columna.titulo().split("\\s+")) {
            palabra = Math.max(palabra, p.length());
        }
        int titulo = (int) Math.ceil(palabra * ANCHO_CARACTER_NEGRITA * escala) + RELLENO;
        int valor = (int) Math.ceil(caracteresDeValorTipico(columna) * ANCHO_CARACTER * escala) + RELLENO;
        return Math.max(titulo, valor);
    }

    private static int caracteresDeValorTipico(ColumnaReporte columna) {
        return switch (columna.tipo()) {
            case TEXTO -> 0;
            case ENTERO -> 6;          // 99,999
            case DECIMAL -> 9;         // 99,999.99
            case CANTIDAD -> 10;       // 9,999.999
            case MONEDA -> 11;         // -$99,999.99
            case COSTO -> 10;          // -$999.9999
            case PORCENTAJE -> 9;      // -100.00 %
            case FECHA -> 10;          // 31/12/2026
            case FECHA_HORA -> 19;     // 31/12/2026 23:59:59
        };
    }

    /** Lineas que necesita el titulo mas largo con los anchos ya repartidos, cortando solo entre palabras. */
    static int lineasEncabezado(List<ColumnaReporte> columnas, int[] anchos, float escala) {
        int maximo = 1;
        for (int i = 0; i < columnas.size(); i++) {
            int caben = Math.max(1, (int) Math.floor((anchos[i] - RELLENO) / (ANCHO_CARACTER_NEGRITA * escala)));
            int lineas = 1;
            int ocupado = 0;
            for (String palabra : columnas.get(i).titulo().split("\\s+")) {
                int largo = palabra.length();
                if (ocupado == 0) {
                    ocupado = largo;
                } else if (ocupado + 1 + largo <= caben) {
                    ocupado += 1 + largo;
                } else {
                    lineas++;
                    ocupado = largo;
                }
            }
            maximo = Math.max(maximo, lineas);
        }
        return maximo;
    }

    private static HorizontalTextAlignEnum alinear(Alineacion alineacion) {
        return switch (alineacion) {
            case IZQUIERDA -> HorizontalTextAlignEnum.LEFT;
            case CENTRO -> HorizontalTextAlignEnum.CENTER;
            case DERECHA -> HorizontalTextAlignEnum.RIGHT;
        };
    }
}
