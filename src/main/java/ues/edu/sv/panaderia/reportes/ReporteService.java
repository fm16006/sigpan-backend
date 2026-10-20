package ues.edu.sv.panaderia.reportes;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.entity.Empresa;
import ues.edu.sv.panaderia.repository.EmpresaRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.reportes.exportacion.PdfReporteExportador;
import ues.edu.sv.panaderia.reportes.exportacion.XlsxReporteExportador;
import ues.edu.sv.panaderia.reportes.modelo.DatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.MetadatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.PaginaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametroAplicado;
import ues.edu.sv.panaderia.reportes.modelo.ParametroReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;
import ues.edu.sv.panaderia.reportes.modelo.ResultadoReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoParametro;

import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Motor de reportes: valida parametros, autoriza por rol, ejecuta la UNICA consulta del reporte y
 * entrega el mismo resultado a la pantalla (JSON paginado), al PDF y a la hoja de calculo.
 */
@Service
public class ReporteService {

    /** Identidad de quien pide el reporte: el rol sale del token, el nombre se resuelve aqui. */
    public record Solicitante(Integer usuarioId, String rol) {
    }

    public record Archivo(String nombre, String tipoContenido, byte[] contenido) {
    }

    public static final String TIPO_PDF = "application/pdf";
    public static final String TIPO_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final Map<String, Reporte> reportes;
    private final ValidadorParametros validador;
    private final ReportesProperties propiedades;
    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final PdfReporteExportador pdf;
    private final XlsxReporteExportador xlsx;
    private final Clock reloj;

    public ReporteService(List<Reporte> reportes, ValidadorParametros validador, ReportesProperties propiedades,
                          UsuarioRepository usuarioRepository, EmpresaRepository empresaRepository,
                          PdfReporteExportador pdf, XlsxReporteExportador xlsx, Clock relojEstablecimiento) {
        this.reportes = reportes.stream().collect(Collectors.toMap(
                Reporte::codigo, Function.identity(), (a, b) -> {
                    throw new IllegalStateException("Codigo de reporte repetido: " + a.codigo());
                }));
        this.validador = validador;
        this.propiedades = propiedades;
        this.usuarioRepository = usuarioRepository;
        this.empresaRepository = empresaRepository;
        this.pdf = pdf;
        this.xlsx = xlsx;
        this.reloj = relojEstablecimiento;
    }

    /** Catalogo: solo los reportes que el rol puede generar, con el contrato completo para armar el formulario. */
    @Transactional(readOnly = true)
    public List<DefinicionReporte> catalogo(String rol) {
        return reportes.values().stream()
                .map(Reporte::definicion)
                .filter(d -> d.permiteA(rol))
                .sorted(Comparator.comparing((DefinicionReporte d) -> d.categoria().ordinal())
                        .thenComparing(DefinicionReporte::codigo))
                .toList();
    }

    @Transactional(readOnly = true)
    public DefinicionReporte definicion(String codigo, String rol) {
        return autorizado(codigo, rol).definicion();
    }

    @Transactional(readOnly = true)
    public PaginaReporte pagina(String codigo, Map<String, String> parametros, int pagina, int tamano,
                                Solicitante solicitante) {

        if (pagina < 0) {
            throw new SolicitudInvalidaException("La página no puede ser negativa.");
        }
        if (tamano < 1 || tamano > propiedades.getTamanoMaximoPagina()) {
            throw new SolicitudInvalidaException(
                    "El tamaño de página debe estar entre 1 y " + propiedades.getTamanoMaximoPagina() + ".");
        }

        ResultadoReporte resultado = generar(codigo, parametros, solicitante);
        int total = resultado.filas().size();
        int desde = (int) Math.min((long) pagina * tamano, total);
        int hasta = Math.min(desde + tamano, total);
        int totalPaginas = (total + tamano - 1) / tamano;

        return new PaginaReporte(
                resultado.definicion().codigo(),
                resultado.definicion().nombre(),
                resultado.definicion().columnas(),
                resultado.filas().subList(desde, hasta),
                resultado.totales(),
                resultado.metadatos(),
                new PaginaReporte.Paginacion(pagina, tamano, total, totalPaginas));
    }

    @Transactional(readOnly = true)
    public Archivo exportarPdf(String codigo, Map<String, String> parametros, Solicitante solicitante) {
        ResultadoReporte resultado = generarParaExportar(codigo, parametros, solicitante);
        return new Archivo(nombreArchivo(resultado, "pdf"), TIPO_PDF, pdf.exportar(resultado, empresa()));
    }

    @Transactional(readOnly = true)
    public Archivo exportarXlsx(String codigo, Map<String, String> parametros, Solicitante solicitante) {
        ResultadoReporte resultado = generarParaExportar(codigo, parametros, solicitante);
        return new Archivo(nombreArchivo(resultado, "xlsx"), TIPO_XLSX, xlsx.exportar(resultado));
    }

    /** Valida, autoriza y ejecuta la unica consulta. Es el origen de los tres formatos. */
    @Transactional(readOnly = true)
    public ResultadoReporte generar(String codigo, Map<String, String> parametros, Solicitante solicitante) {

        Reporte reporte = autorizado(codigo, solicitante.rol());
        DefinicionReporte definicion = reporte.definicion();
        ParametrosReporte tipados = validador.validar(definicion, parametros);

        DatosReporte datos = reporte.consultar(tipados);

        MetadatosReporte metadatos = new MetadatosReporte(
                describir(definicion, tipados),
                LocalDateTime.now(reloj).withNano(0),
                nombreDe(solicitante.usuarioId()));

        return new ResultadoReporte(definicion, datos.filas(), datos.totales(), metadatos,
                sufijoArchivo(definicion, tipados, metadatos.generadoEn().toLocalDate()));
    }

    private ResultadoReporte generarParaExportar(String codigo, Map<String, String> parametros,
                                                 Solicitante solicitante) {
        ResultadoReporte resultado = generar(codigo, parametros, solicitante);
        if (resultado.filas().size() > propiedades.getFilasMaximasExportacion()) {
            throw new SolicitudInvalidaException("El reporte tiene " + resultado.filas().size()
                    + " filas y el máximo para exportar es " + propiedades.getFilasMaximasExportacion()
                    + ". Acotá los parámetros.");
        }
        return resultado;
    }

    private Reporte autorizado(String codigo, String rol) {

        Reporte reporte = reportes.get(codigo == null ? "" : codigo.toUpperCase());
        if (reporte == null) {
            throw new RecursoNoEncontradoException("El reporte " + codigo + " no existe.");
        }
        DefinicionReporte definicion = reporte.definicion();
        if (!definicion.permiteA(rol)) {
            // El CAJERO nunca ve costos ni margenes (HU-03): el contrato lo impide aunque se liste el rol.
            if (Roles.CAJERO.equals(rol) && definicion.exponeCostos()) {
                throw new AccesoDenegadoException("El cajero no tiene acceso a costos ni márgenes.");
            }
            throw new AccesoDenegadoException("No tenés permiso para generar el reporte " + definicion.codigo() + ".");
        }
        return reporte;
    }

    private List<ParametroAplicado> describir(DefinicionReporte definicion, ParametrosReporte valores) {

        List<ParametroAplicado> aplicados = new ArrayList<>();
        for (ParametroReporte p : definicion.parametros()) {
            switch (p.tipo()) {
                case RANGO_FECHAS -> aplicados.add(new ParametroAplicado(p.clave(), p.etiqueta(),
                        valores.fechaObligatoria(p.clave()).format(FormateadorValores.FECHA) + " al "
                                + valores.fechaObligatoria(p.claveHasta()).format(FormateadorValores.FECHA)));
                case FECHA -> valores.fecha(p.clave()).ifPresent(f -> aplicados.add(
                        new ParametroAplicado(p.clave(), p.etiqueta(), f.format(FormateadorValores.FECHA))));
                case ENTERO -> valores.entero(p.clave()).ifPresent(n -> aplicados.add(
                        new ParametroAplicado(p.clave(), p.etiqueta(), String.valueOf(n))));
                case LISTA -> aplicados.add(new ParametroAplicado(p.clave(), p.etiqueta(),
                        valores.texto(p.clave())
                                .map(v -> p.opciones().stream().filter(o -> o.valor().equals(v))
                                        .findFirst().map(o -> o.etiqueta()).orElse(v))
                                .orElse(p.textoSinFiltro())));
                case BOOLEANO -> aplicados.add(new ParametroAplicado(p.clave(), p.etiqueta(),
                        valores.booleano(p.clave()) ? "Sí" : "No"));
            }
        }
        return aplicados;
    }

    private String nombreDe(Integer usuarioId) {
        if (usuarioId == null) {
            return "—";
        }
        return usuarioRepository.findById(usuarioId)
                .map(u -> u.getNombre())
                .orElse("Usuario " + usuarioId);
    }

    private Empresa empresa() {
        return empresaRepository.findById(Empresa.ID_UNICO).orElse(null);
    }

    /** RG-01_ventas-globales_2026-10-01_2026-10-19.pdf */
    static String nombreArchivo(ResultadoReporte resultado, String extension) {
        DefinicionReporte d = resultado.definicion();
        String nombre = d.codigo() + "_" + d.slug() + "_" + resultado.sufijoArchivo();
        return Normalizer.normalize(nombre, Normalizer.Form.NFD).replaceAll("[^A-Za-z0-9._-]", "") + "." + extension;
    }

    /** Las fechas del reporte en ISO (rango o fecha de corte); si no tiene, la fecha en que se generó. */
    private static String sufijoArchivo(DefinicionReporte definicion, ParametrosReporte valores, LocalDate hoy) {
        List<String> fechas = new ArrayList<>();
        for (ParametroReporte p : definicion.parametros()) {
            if (p.tipo() == TipoParametro.RANGO_FECHAS) {
                fechas.add(valores.fechaObligatoria(p.clave()).toString());
                fechas.add(valores.fechaObligatoria(p.claveHasta()).toString());
            } else if (p.tipo() == TipoParametro.FECHA) {
                valores.fecha(p.clave()).ifPresent(f -> fechas.add(f.toString()));
            }
        }
        return fechas.isEmpty() ? hoy.toString() : String.join("_", fechas);
    }
}
