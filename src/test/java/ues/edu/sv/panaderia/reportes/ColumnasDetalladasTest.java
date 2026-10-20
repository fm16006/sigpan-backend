package ues.edu.sv.panaderia.reportes;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.reportes.exportacion.PdfReporteExportador;
import ues.edu.sv.panaderia.reportes.exportacion.XlsxReporteExportador;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.MetadatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.ResultadoReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Los dos tipos de columna que agregan los reportes detallados (CANTIDAD, FECHA_HORA) y el recorte solo en el PDF. */
class ColumnasDetalladasTest {

    @Test
    @DisplayName("CANTIDAD escribe siempre 3 decimales (la escala del inventario) y no pierde el tercero")
    void cantidad() {
        assertEquals("12.000", FormateadorValores.formatear(TipoColumna.CANTIDAD, 12L));
        assertEquals("0.367", FormateadorValores.formatear(TipoColumna.CANTIDAD, new BigDecimal("0.367")));
        assertEquals("1,234.500", FormateadorValores.formatear(TipoColumna.CANTIDAD, new BigDecimal("1234.5")));
        assertEquals("-2.500", FormateadorValores.formatear(TipoColumna.CANTIDAD, new BigDecimal("-2.5")));
        assertEquals("", FormateadorValores.formatear(TipoColumna.CANTIDAD, null));
        // DECIMAL sigue en 2 decimales: no cambió
        assertEquals("0.37", FormateadorValores.formatear(TipoColumna.DECIMAL, new BigDecimal("0.367")));
    }

    @Test
    @DisplayName("FECHA_HORA escribe dd/MM/aaaa HH:mm:ss")
    void fechaHora() {
        assertEquals("19/10/2026 14:05:09",
                FormateadorValores.formatear(TipoColumna.FECHA_HORA, LocalDateTime.of(2026, 10, 19, 14, 5, 9)));
        assertEquals("19/10/2026 00:00:00",
                FormateadorValores.formatear(TipoColumna.FECHA_HORA, LocalDateTime.of(2026, 10, 19, 0, 0)));
        assertEquals("", FormateadorValores.formatear(TipoColumna.FECHA_HORA, null));
    }

    @Test
    @DisplayName("el recorte con «…» respeta el límite de la columna, no corta de más y no parte un par sustituto")
    void recorte() {
        ColumnaReporte libre = ColumnaReporte.de("a", "A", TipoColumna.TEXTO);
        ColumnaReporte limitada = libre.recortadaEnPdf(10);

        assertEquals("x".repeat(500), PdfReporteExportador.recortar(libre, "x".repeat(500)));
        assertEquals("1234567890", PdfReporteExportador.recortar(limitada, "1234567890"));
        assertEquals("123456789…", PdfReporteExportador.recortar(limitada, "12345678901"));
        assertEquals(10, PdfReporteExportador.recortar(limitada, "x".repeat(5000)).length());
        // un emoji (dos unidades UTF-16) no queda partido por la mitad
        String recortado = PdfReporteExportador.recortar(limitada, "12345678😀 resto");
        assertEquals("12345678…", recortado);
        assertFalse(Character.isHighSurrogate(recortado.charAt(recortado.length() - 2)));
        assertEquals("…", PdfReporteExportador.recortar(libre.recortadaEnPdf(1), "abc"));
    }

    @Test
    @DisplayName("el límite del PDF no viaja al cliente (el JSON de la columna no lo trae) y el peso y la alineación se conservan")
    void limiteNoViaja() throws Exception {
        ColumnaReporte columna = ColumnaReporte.de("valor", "Valor", TipoColumna.TEXTO, 8).recortadaEnPdf(320);
        assertEquals(320, columna.maxCaracteresPdf());
        assertEquals(8, columna.peso());
        String json = new ObjectMapper().writeValueAsString(columna);
        assertFalse(json.contains("maxCaracteresPdf"), json);
        assertTrue(json.contains("\"peso\":8"), json);
        assertEquals(0, ColumnaReporte.de("a", "A", TipoColumna.TEXTO).maxCaracteresPdf());
    }

    @Test
    @DisplayName("XLSX: CANTIDAD y FECHA_HORA salen como celdas numéricas con su formato, no como texto")
    void xlsx() throws Exception {
        DefinicionReporte definicion = new DefinicionReporte("RD-99", "Prueba", "prueba", CategoriaReporte.DETALLADO, "d",
                List.of(), List.of(
                ColumnaReporte.de("cuando", "Cuándo", TipoColumna.FECHA_HORA),
                ColumnaReporte.de("cantidad", "Cantidad", TipoColumna.CANTIDAD)),
                List.of(Roles.ADMINISTRADOR), false, null);
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("cuando", LocalDateTime.of(2032, 3, 5, 10, 15, 30));
        fila.put("cantidad", new BigDecimal("0.367"));
        ResultadoReporte resultado = new ResultadoReporte(definicion, List.of(fila), null,
                new MetadatosReporte(List.of(), LocalDateTime.of(2026, 10, 19, 12, 0), "Ana"), "2032-03-05");

        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(new XlsxReporteExportador().exportar(resultado)))) {
            Sheet hoja = libro.getSheetAt(0);
            Row datos = hoja.getRow(hoja.getPaneInformation().getHorizontalSplitPosition());
            Cell cuando = datos.getCell(0);
            assertEquals(CellType.NUMERIC, cuando.getCellType());
            assertTrue(DateUtil.isCellDateFormatted(cuando));
            assertEquals(LocalDateTime.of(2032, 3, 5, 10, 15, 30), cuando.getLocalDateTimeCellValue());
            assertEquals("dd/mm/yyyy hh:mm:ss", cuando.getCellStyle().getDataFormatString());
            assertEquals(CellType.NUMERIC, datos.getCell(1).getCellType());
            assertEquals(0.367, datos.getCell(1).getNumericCellValue(), 0.0000001);
            assertEquals("#,##0.000", datos.getCell(1).getCellStyle().getDataFormatString());
        }
    }
}
