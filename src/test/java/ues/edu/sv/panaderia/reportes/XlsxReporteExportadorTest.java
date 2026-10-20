package ues.edu.sv.panaderia.reportes;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.reportes.exportacion.XlsxReporteExportador;
import ues.edu.sv.panaderia.reportes.modelo.ResultadoReporte;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XlsxReporteExportadorTest {

    private final XlsxReporteExportador exportador = new XlsxReporteExportador();

    @Test
    @DisplayName("la hoja trae título, parámetros, encabezado en negrita inmovilizado y valores numéricos con formato")
    void estructuraYFormatos() throws Exception {
        ResultadoReporte resultado = PdfReporteExportadorTest.resultado(PdfReporteExportadorTest.definicion(6), 3);

        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(exportador.exportar(resultado)))) {
            Sheet hoja = libro.getSheetAt(0);

            assertEquals("RG-99 · Prueba de piñas y añejos", hoja.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Corte:", hoja.getRow(1).getCell(0).getStringCellValue());
            assertEquals("01/10/2026", hoja.getRow(1).getCell(1).getStringCellValue());
            assertTrue(hoja.getRow(2).getCell(1).getStringCellValue().contains("María Pérez"));

            int filaEncabezado = hoja.getPaneInformation().getHorizontalSplitPosition() - 1;
            Row encabezado = hoja.getRow(filaEncabezado);
            assertEquals("Descripción", encabezado.getCell(0).getStringCellValue());
            assertTrue(libro.getFontAt(encabezado.getCell(0).getCellStyle().getFontIndex()).getBold());

            Row primera = hoja.getRow(filaEncabezado + 1);
            assertEquals("Pan francés número 0 ñandú", primera.getCell(0).getStringCellValue());
            assertEquals(CellType.NUMERIC, primera.getCell(1).getCellType());          // entero
            assertEquals(CellType.NUMERIC, primera.getCell(2).getCellType());          // moneda
            assertEquals("$#,##0.00", primera.getCell(2).getCellStyle().getDataFormatString());
            assertEquals(1234.50, primera.getCell(2).getNumericCellValue(), 0.0001);
            assertEquals("#,##0", primera.getCell(1).getCellStyle().getDataFormatString());
            assertEquals("#,##0.00", primera.getCell(3).getCellStyle().getDataFormatString());
            assertEquals("#,##0.00\" %\"", primera.getCell(4).getCellStyle().getDataFormatString());

            Cell fecha = primera.getCell(5);
            assertEquals(CellType.NUMERIC, fecha.getCellType());
            assertTrue(DateUtil.isCellDateFormatted(fecha));
            assertEquals(LocalDate.of(2026, 10, 1), fecha.getLocalDateTimeCellValue().toLocalDate());

            Row totales = hoja.getRow(filaEncabezado + 4);
            assertEquals("Totales", totales.getCell(0).getStringCellValue());
            assertEquals(new BigDecimal("10234.50").doubleValue(), totales.getCell(2).getNumericCellValue(), 0.0001);

            // Ancho calculado sin fuentes del sistema, acotado.
            assertTrue(hoja.getColumnWidth(0) > hoja.getColumnWidth(1));
        }
    }

    @Test
    @DisplayName("sin filas genera una hoja válida solo con encabezado y totales")
    void sinFilas() throws Exception {
        ResultadoReporte resultado = PdfReporteExportadorTest.resultado(PdfReporteExportadorTest.definicion(3), 0);
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(exportador.exportar(resultado)))) {
            Sheet hoja = libro.getSheetAt(0);
            int filaEncabezado = hoja.getPaneInformation().getHorizontalSplitPosition() - 1;
            assertEquals("Totales", hoja.getRow(filaEncabezado + 1).getCell(0).getStringCellValue());
        }
    }
}
