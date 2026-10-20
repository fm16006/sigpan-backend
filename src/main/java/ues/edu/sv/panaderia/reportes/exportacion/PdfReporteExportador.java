package ues.edu.sv.panaderia.reportes.exportacion;

import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import net.sf.jasperreports.pdf.JRPdfExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import net.sf.jasperreports.pdf.SimplePdfExporterConfiguration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.entity.Empresa;
import ues.edu.sv.panaderia.reportes.FormateadorValores;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametroAplicado;
import ues.edu.sv.panaderia.reportes.modelo.ResultadoReporte;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Genera el PDF de un reporte con JasperReports a partir del mismo {@link ResultadoReporte} que ve la
 * pantalla. Las plantillas se compilan una sola vez y se guardan en cache. Usa la plantilla generica salvo
 * que la definicion indique una {@code .jrxml} propia en el classpath.
 *
 * <p>Las fuentes son DejaVu Sans, incrustadas en el PDF y tomadas del JAR (jasperreports-fonts): no se
 * depende de ninguna fuente del sistema, de modo que tildes y ñ salen igual en cualquier servidor.</p>
 */
@Component
public class PdfReporteExportador {

    private static final Locale LOCALE = Locale.forLanguageTag("es-SV");

    private final Map<String, JasperReport> plantillas = new ConcurrentHashMap<>();

    public byte[] exportar(ResultadoReporte resultado, Empresa empresa) {

        DefinicionReporte definicion = resultado.definicion();
        try {
            JasperReport plantilla = plantilla(definicion);
            JasperPrint impreso = JasperFillManager.fillReport(plantilla, parametros(resultado, empresa),
                    new JRMapCollectionDataSource(filas(resultado)));

            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            JRPdfExporter exportador = new JRPdfExporter();
            exportador.setExporterInput(new SimpleExporterInput(impreso));
            exportador.setExporterOutput(new SimpleOutputStreamExporterOutput(salida));
            SimplePdfExporterConfiguration configuracion = new SimplePdfExporterConfiguration();
            configuracion.setMetadataTitle(definicion.codigo() + " " + definicion.nombre());
            configuracion.setMetadataAuthor(resultado.metadatos().generadoPor());
            configuracion.setMetadataCreator("SIGPAN");
            exportador.setConfiguration(configuracion);
            exportador.exportReport();
            return salida.toByteArray();
        } catch (JRException | IOException e) {
            throw new IllegalStateException("No se pudo generar el PDF del reporte " + definicion.codigo(), e);
        }
    }

    /** Plantilla compilada y en cache: propia del reporte o la generica segun sus columnas. */
    JasperReport plantilla(DefinicionReporte definicion) throws JRException, IOException {

        if (definicion.plantillaPropia() != null) {
            return compilada("propia:" + definicion.plantillaPropia(), () -> {
                try (InputStream entrada = new ClassPathResource(definicion.plantillaPropia()).getInputStream()) {
                    return JasperCompileManager.compileReport(entrada);
                }
            });
        }

        String clave = "generica:" + definicion.columnas().stream()
                .map(c -> c.clave() + "/" + c.alineacion() + "/" + c.peso() + "/" + c.titulo())
                .collect(Collectors.joining("|"));
        return compilada(clave, () -> JasperCompileManager.compileReport(
                PlantillaPdfGenerica.disenar("reporte_" + definicion.codigo().replace('-', '_'),
                        definicion.columnas())));
    }

    /** Cuantas plantillas hay compiladas (para verificar que no se compila en cada peticion). */
    int plantillasEnCache() {
        return plantillas.size();
    }

    private interface Compilador {
        JasperReport compilar() throws JRException, IOException;
    }

    private JasperReport compilada(String clave, Compilador compilador) throws JRException, IOException {
        JasperReport existente = plantillas.get(clave);
        if (existente != null) {
            return existente;
        }
        synchronized (plantillas) {
            existente = plantillas.get(clave);
            if (existente == null) {
                existente = compilador.compilar();
                plantillas.put(clave, existente);
            }
            return existente;
        }
    }

    private Map<String, Object> parametros(ResultadoReporte resultado, Empresa empresa) {

        DefinicionReporte definicion = resultado.definicion();
        Map<String, Object> parametros = new HashMap<>();
        parametros.put(JRParameter.REPORT_LOCALE, LOCALE);
        parametros.put("EMPRESA_NOMBRE", empresa == null ? "SIGPAN" : empresa.getNombreComercial());
        parametros.put("EMPRESA_RAZON_SOCIAL", empresa == null ? "—" : empresa.getRazonSocial());
        parametros.put("EMPRESA_NIT", empresa == null ? "—" : empresa.getNit());
        parametros.put("CODIGO", definicion.codigo());
        parametros.put("TITULO", definicion.nombre());
        parametros.put("PARAMETROS", resultado.metadatos().parametros().stream()
                .map((ParametroAplicado p) -> p.etiqueta() + ": " + p.valor())
                .collect(Collectors.joining("     ")));
        parametros.put("GENERADO", "Generado el "
                + resultado.metadatos().generadoEn().format(FormateadorValores.FECHA_HORA)
                + " por " + resultado.metadatos().generadoPor());
        parametros.put("CON_TOTALES", resultado.totales() != null);
        parametros.put("SIN_FILAS", resultado.filas().isEmpty());
        parametros.put("TOTALES", resultado.totales() == null ? Map.of() : textos(definicion, resultado.totales()));
        return parametros;
    }

    private Collection<Map<String, ?>> filas(ResultadoReporte resultado) {
        List<Map<String, ?>> filas = new ArrayList<>();
        for (Map<String, Object> fila : resultado.filas()) {
            filas.add(textos(resultado.definicion(), fila));
        }
        return filas;
    }

    /** Una fila con sus valores ya formateados como texto, bajo los nombres c0..cN que usa la plantilla. */
    private Map<String, Object> textos(DefinicionReporte definicion, Map<String, Object> fila) {
        Map<String, Object> textos = new LinkedHashMap<>();
        List<ColumnaReporte> columnas = definicion.columnas();
        for (int i = 0; i < columnas.size(); i++) {
            ColumnaReporte columna = columnas.get(i);
            textos.put("c" + i, recortar(columna, FormateadorValores.formatear(columna.tipo(), fila.get(columna.clave()))));
        }
        return textos;
    }

    /** Recorta con "…" los textos que superan el limite de la columna; solo afecta al PDF. */
    public static String recortar(ColumnaReporte columna, String texto) {
        int maximo = columna.maxCaracteresPdf();
        if (maximo <= 0 || texto.length() <= maximo) {
            return texto;
        }
        int corte = maximo - 1;
        if (corte > 0 && Character.isHighSurrogate(texto.charAt(corte - 1))) {
            corte--;
        }
        return texto.substring(0, corte) + "…";
    }
}
