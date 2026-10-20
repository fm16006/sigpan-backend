package ues.edu.sv.panaderia.reportes;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.entity.Empresa;
import ues.edu.sv.panaderia.reportes.exportacion.PdfReporteExportador;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.MetadatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametroAplicado;
import ues.edu.sv.panaderia.reportes.modelo.ParametroReporte;
import ues.edu.sv.panaderia.reportes.modelo.ResultadoReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El PDF se genera sin fuentes del sistema: tildes y ñ salen bien y la fuente va incrustada. */
class PdfReporteExportadorTest {

    private final PdfReporteExportador exportador = new PdfReporteExportador();

    static DefinicionReporte definicion(int columnas) {
        return definicion(columnas, null);
    }

    static DefinicionReporte definicion(int columnas, String plantillaPropia) {
        List<ColumnaReporte> lista = new ArrayList<>();
        lista.add(ColumnaReporte.de("nombre", "Descripción", TipoColumna.TEXTO, 4));
        TipoColumna[] tipos = {TipoColumna.ENTERO, TipoColumna.MONEDA, TipoColumna.DECIMAL, TipoColumna.PORCENTAJE,
                TipoColumna.FECHA};
        for (int i = 1; i < columnas; i++) {
            lista.add(ColumnaReporte.de("c" + i, "Col " + i, tipos[(i - 1) % tipos.length]));
        }
        return new DefinicionReporte("RG-99", "Prueba de piñas y añejos", "prueba", CategoriaReporte.GENERAL,
                "Decisión de prueba", List.of(ParametroReporte.fecha("corte", "Corte", true, null)), lista,
                List.of(Roles.ADMINISTRADOR), false, plantillaPropia);
    }

    static ResultadoReporte resultado(DefinicionReporte definicion, int filas) {
        List<Map<String, Object>> datos = new ArrayList<>();
        for (int f = 0; f < filas; f++) {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("nombre", "Pan francés número " + f + " ñandú");
            valoresNumericos(definicion, fila, f);
            datos.add(fila);
        }
        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("nombre", "Totales");
        valoresNumericos(definicion, totales, 9000);
        return new ResultadoReporte(definicion, datos, totales, new MetadatosReporte(
                List.of(new ParametroAplicado("corte", "Corte", "01/10/2026")),
                LocalDateTime.of(2026, 10, 19, 14, 5), "María Pérez"), "2026-10-19");
    }

    private static void valoresNumericos(DefinicionReporte definicion, Map<String, Object> fila, int n) {
        for (ColumnaReporte columna : definicion.columnas()) {
            switch (columna.tipo()) {
                case ENTERO -> fila.put(columna.clave(), (long) n * 1000);
                case MONEDA -> fila.put(columna.clave(), new BigDecimal("1234.50").add(BigDecimal.valueOf(n)));
                case DECIMAL -> fila.put(columna.clave(), new BigDecimal("0.50").add(BigDecimal.valueOf(n)));
                case PORCENTAJE -> fila.put(columna.clave(), new BigDecimal("12.50"));
                case FECHA -> fila.put(columna.clave(), LocalDate.of(2026, 10, 1));
                default -> {
                }
            }
        }
    }

    private static Empresa empresa() {
        return Empresa.builder().id(1).nombreComercial("Panadería SigPan").razonSocial("SigPan, S.A. de C.V.")
                .nit("0614-010203-104-5").build();
    }

    static String texto(byte[] pdf) throws IOException {
        try (PDDocument documento = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(documento).replace(' ', ' ');
        }
    }

    @Test
    @DisplayName("el PDF trae encabezado de empresa, parámetros, usuario, tildes, ñ y totales")
    void contenidoBasico() throws Exception {
        byte[] pdf = exportador.exportar(resultado(definicion(4), 3), empresa());

        String texto = texto(pdf);
        assertTrue(texto.contains("Panadería SigPan"), texto);
        assertTrue(texto.contains("SigPan, S.A. de C.V."), texto);
        assertTrue(texto.contains("0614-010203-104-5"), texto);
        assertTrue(texto.contains("RG-99"), texto);
        assertTrue(texto.contains("Prueba de piñas y añejos"), texto);
        assertTrue(texto.contains("Corte: 01/10/2026"), texto);
        assertTrue(texto.contains("María Pérez"), texto);
        assertTrue(texto.contains("19/10/2026 14:05"), texto);
        assertTrue(texto.contains("Pan francés número 2 ñandú"), texto);
        assertTrue(texto.contains("Totales"), texto);
        assertTrue(texto.contains("$10,234.50"), texto);
        assertTrue(texto.contains("Página 1 de 1"), texto);
    }

    @Test
    @DisplayName("la fuente DejaVu Sans va incrustada: no depende de fuentes del sistema")
    void fuenteIncrustada() throws Exception {
        byte[] pdf = exportador.exportar(resultado(definicion(4), 3), empresa());

        try (PDDocument documento = Loader.loadPDF(pdf)) {
            PDResources recursos = documento.getPage(0).getResources();
            List<PDFont> fuentes = new ArrayList<>();
            for (var nombre : recursos.getFontNames()) {
                fuentes.add(recursos.getFont(nombre));
            }
            assertFalse(fuentes.isEmpty());
            for (PDFont fuente : fuentes) {
                assertTrue(fuente.isEmbedded(), "Fuente no incrustada: " + fuente.getName());
                assertTrue(fuente.getName().contains("DejaVuSans"), fuente.getName());
            }
        }
    }

    @Test
    @DisplayName("papel carta: vertical con pocas columnas y horizontal con muchas")
    void orientacion() throws Exception {
        try (PDDocument vertical = Loader.loadPDF(exportador.exportar(resultado(definicion(4), 1), empresa()));
             PDDocument horizontal = Loader.loadPDF(exportador.exportar(resultado(definicion(11), 1), empresa()))) {
            assertEquals(612f, anchoVisible(vertical), 0.5f);
            assertEquals(792f, altoVisible(vertical), 0.5f);
            assertEquals(792f, anchoVisible(horizontal), 0.5f);
            assertEquals(612f, altoVisible(horizontal), 0.5f);
        }
    }

    /** Medidas tal como las ve quien abre el PDF (un PDF horizontal puede venir con /Rotate 90). */
    private static float anchoVisible(PDDocument documento) {
        var pagina = documento.getPage(0);
        boolean girada = pagina.getRotation() % 180 != 0;
        return girada ? pagina.getMediaBox().getHeight() : pagina.getMediaBox().getWidth();
    }

    private static float altoVisible(PDDocument documento) {
        var pagina = documento.getPage(0);
        boolean girada = pagina.getRotation() % 180 != 0;
        return girada ? pagina.getMediaBox().getWidth() : pagina.getMediaBox().getHeight();
    }

    @Test
    @DisplayName("pagina y numera 'Página X de Y' cuando hay muchas filas")
    void variasPaginas() throws Exception {
        byte[] pdf = exportador.exportar(resultado(definicion(4), 120), empresa());
        try (PDDocument documento = Loader.loadPDF(pdf)) {
            int paginas = documento.getNumberOfPages();
            assertTrue(paginas > 1);
            String texto = texto(pdf);
            assertTrue(texto.contains("Página 1 de " + paginas), texto);
            assertTrue(texto.contains("Página " + paginas + " de " + paginas), texto);
        }
    }

    @Test
    @DisplayName("sin filas muestra el aviso y sigue siendo un PDF válido")
    void sinFilas() throws Exception {
        byte[] pdf = exportador.exportar(resultado(definicion(4), 0), empresa());
        assertTrue(texto(pdf).contains("No hay registros para los parámetros seleccionados."));
    }

    @Test
    @DisplayName("la plantilla se compila una sola vez y queda en caché")
    void cacheDePlantillas() throws Exception {
        DefinicionReporte definicion = definicion(4);
        exportador.exportar(resultado(definicion, 1), empresa());
        exportador.exportar(resultado(definicion, 5), empresa());
        exportador.exportar(resultado(definicion, 7), null);

        var metodo = PdfReporteExportador.class.getDeclaredMethod("plantillasEnCache");
        metodo.setAccessible(true);
        assertEquals(1, metodo.invoke(exportador));
    }

    @Test
    @DisplayName("un reporte puede usar su propia plantilla .jrxml, también en caché")
    void plantillaPropia() throws Exception {
        DefinicionReporte propia = definicion(3, "reportes/plantillas/prueba.jrxml");
        byte[] pdf = exportador.exportar(resultado(propia, 2), empresa());
        exportador.exportar(resultado(propia, 2), empresa());

        String texto = texto(pdf);
        assertTrue(texto.contains("PLANTILLA PROPIA RG-99 Prueba de piñas y añejos"), texto);
        assertTrue(texto.contains("Pan francés número 1 ñandú"), texto);
        assertFalse(texto.contains("Razón social"), texto);

        var metodo = PdfReporteExportador.class.getDeclaredMethod("plantillasEnCache");
        metodo.setAccessible(true);
        assertEquals(1, metodo.invoke(exportador));
    }
}
