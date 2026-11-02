package ues.edu.sv.panaderia.reportes.sumarizados;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.reportes.Reporte;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.ConsultaBase;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.FiltroVentas;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametroReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * RS-01 Resumen mensual de ventas por categoria y canal: compara el mostrador con el canal en linea y su
 * evolucion mes a mes. Parte de las ventas netas de la capa base (mostrador sin anuladas, DD-01; pedidos en linea
 * solo entregados, DD-07) y reparte cada linea en la categoria que el producto tiene hoy en el catalogo.
 *
 * <p>El rango se toma en meses completos (del mes de la fecha inicial al mes de la final) para que cada mes se
 * compare contra otro completo; el mes anterior al primero se consulta solo para calcular su variacion.</p>
 */
@Component
@RequiredArgsConstructor
public class Rs01VentasMensualesCategoriaCanal implements Reporte {

    public static final String CODIGO = "RS-01";
    static final String TODAS_LAS_CATEGORIAS = "Todas las categorías";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("mes", "Mes", TipoColumna.TEXTO, 3),
            ColumnaReporte.de("categoria", "Categoría", TipoColumna.TEXTO, 4),
            ColumnaReporte.de("ventaMostrador", "Venta neta mostrador", TipoColumna.MONEDA),
            ColumnaReporte.de("ventaEnLinea", "Venta neta en línea", TipoColumna.MONEDA),
            ColumnaReporte.de("total", "Total", TipoColumna.MONEDA),
            ColumnaReporte.de("participacionEnLinea", "Participación en línea", TipoColumna.PORCENTAJE),
            ColumnaReporte.de("variacion", "Variación vs. mes anterior", TipoColumna.PORCENTAJE));

    private final ConsultasVentasBase base;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock reloj;

    private record Celda(BigDecimal mostrador, BigDecimal enLinea) {

        static final Celda VACIA = new Celda(BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2));

        BigDecimal total() {
            return mostrador.add(enLinea);
        }

        Celda mas(Celda otra) {
            return new Celda(mostrador.add(otra.mostrador), enLinea.add(otra.enLinea));
        }
    }

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);
        return new DefinicionReporte(
                CODIGO,
                "Resumen mensual de ventas por categoría y canal",
                "ventas-mensuales-categoria-canal",
                CategoriaReporte.SUMARIZADO,
                "Comparar el desempeño del mostrador frente al canal en línea y su evolución mes a mes.",
                List.of(ParametroReporte.rangoFechas("desde", "hasta", "Meses",
                                hoy.withDayOfMonth(1).minusMonths(5).toString(), hoy.toString())
                        .conAyuda("Se toman los meses completos que abarca el rango. Importes sin IVA.")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.AUDITOR),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        YearMonth primero = YearMonth.from(parametros.fechaObligatoria("desde"));
        YearMonth ultimo = YearMonth.from(parametros.fechaObligatoria("hasta"));

        // Un mes antes del primero, solo para la variacion del primer mes.
        ConsultaBase consulta = base.ventasNetas(new FiltroVentas(
                primero.minusMonths(1).atDay(1), ultimo.atEndOfMonth(), null));
        consulta.parametros().addValue("sinCategoria", SumarizadosComunes.SIN_CATEGORIA);

        Map<YearMonth, Map<String, Celda>> porMes = new TreeMap<>();
        jdbc.query(SumarizadosComunes.conVentasNetas(consulta) + """
                SELECT date_trunc('month', vn.fecha)::date AS mes,
                       COALESCE(c.nombre, :sinCategoria)   AS categoria,
                       COALESCE(SUM(%1$s) FILTER (WHERE vn.tipo = 'MOSTRADOR'), 0) AS mostrador,
                       COALESCE(SUM(%1$s) FILTER (WHERE vn.tipo <> 'MOSTRADOR'), 0) AS en_linea
                FROM vn
                JOIN venta_detalle d ON d.venta_id = vn.id
                JOIN productos p ON p.id = d.producto_id
                LEFT JOIN categorias c ON c.id = p.categoria_id
                GROUP BY 1, 2
                """.formatted(SumarizadosComunes.NETO_SIN_IVA),
                consulta.parametros(),
                rs -> {
                    porMes.computeIfAbsent(YearMonth.from(rs.getDate("mes").toLocalDate()), m -> new HashMap<>())
                            .put(rs.getString("categoria"), new Celda(
                                    SumarizadosComunes.dos(rs.getBigDecimal("mostrador")),
                                    SumarizadosComunes.dos(rs.getBigDecimal("en_linea"))));
                });

        List<Map<String, Object>> filas = new ArrayList<>();
        Celda acumulado = Celda.VACIA;

        for (YearMonth mes = primero; !mes.isAfter(ultimo); mes = mes.plusMonths(1)) {
            Map<String, Celda> actual = porMes.getOrDefault(mes, Map.of());
            Map<String, Celda> anterior = porMes.getOrDefault(mes.minusMonths(1), Map.of());

            // Una categoria que vendio el mes anterior y este no sigue apareciendo: su caida es parte de la lectura.
            TreeSet<String> categorias = new TreeSet<>(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));
            categorias.addAll(actual.keySet());
            categorias.addAll(anterior.keySet());

            Celda totalMes = Celda.VACIA;
            Celda totalAnterior = Celda.VACIA;
            String nombreMes = SumarizadosComunes.nombreMes(mes.atDay(1));

            for (String categoria : categorias) {
                Celda celda = actual.getOrDefault(categoria, Celda.VACIA);
                Celda previa = anterior.getOrDefault(categoria, Celda.VACIA);
                filas.add(fila(nombreMes, categoria, celda, previa));
                totalMes = totalMes.mas(celda);
                totalAnterior = totalAnterior.mas(previa);
            }
            filas.add(fila(nombreMes, TODAS_LAS_CATEGORIAS, totalMes, totalAnterior));
            acumulado = acumulado.mas(totalMes);
        }

        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("mes", "Totales");
        totales.put("categoria", TODAS_LAS_CATEGORIAS);
        totales.put("ventaMostrador", acumulado.mostrador());
        totales.put("ventaEnLinea", acumulado.enLinea());
        totales.put("total", acumulado.total());
        totales.put("participacionEnLinea", SumarizadosComunes.porcentaje(acumulado.enLinea(), acumulado.total()));

        return new DatosReporte(filas, totales);
    }

    private static Map<String, Object> fila(String mes, String categoria, Celda celda, Celda previa) {

        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("mes", mes);
        fila.put("categoria", categoria);
        fila.put("ventaMostrador", celda.mostrador());
        fila.put("ventaEnLinea", celda.enLinea());
        fila.put("total", celda.total());
        fila.put("participacionEnLinea", SumarizadosComunes.porcentaje(celda.enLinea(), celda.total()));
        // Sin venta el mes anterior no hay contra que comparar: la celda queda vacia, no en 0 %.
        fila.put("variacion", previa.total().signum() == 0 ? null
                : celda.total().subtract(previa.total()).multiply(BigDecimal.valueOf(100))
                        .divide(previa.total(), 2, RoundingMode.HALF_UP));
        return fila;
    }
}
