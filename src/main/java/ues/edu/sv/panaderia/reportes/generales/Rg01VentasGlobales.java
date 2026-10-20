package ues.edu.sv.panaderia.reportes.generales;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.reportes.FormateadorValores;
import ues.edu.sv.panaderia.reportes.Reporte;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.ConsultaBase;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.FiltroVentas;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.OpcionParametro;
import ues.edu.sv.panaderia.reportes.modelo.ParametroReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RG-01 Ventas globales por periodo: comportamiento total del negocio y comparacion entre periodos.
 * Parte de las ventas netas de la capa base (mostrador sin anuladas, DD-01; pedidos en linea solo entregados, DD-07) y agrupa por dia, semana o mes.
 */
@Component
@RequiredArgsConstructor
public class Rg01VentasGlobales implements Reporte {

    public static final String CODIGO = "RG-01";

    public static final String AGRUPACION_DIA = "DIA";
    public static final String AGRUPACION_SEMANA = "SEMANA";
    public static final String AGRUPACION_MES = "MES";

    private static final String[] MESES = {
            "enero", "febrero", "marzo", "abril", "mayo", "junio",
            "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
    };

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("periodo", "Período", TipoColumna.TEXTO, 6),
            ColumnaReporte.de("ventas", "Ventas", TipoColumna.ENTERO),
            ColumnaReporte.de("ventasMostrador", "Mostrador", TipoColumna.ENTERO, 3),
            ColumnaReporte.de("ventasEnLinea", "En línea", TipoColumna.ENTERO, 3),
            ColumnaReporte.de("subtotal", "Subtotal", TipoColumna.MONEDA),
            ColumnaReporte.de("descuentos", "Descuentos", TipoColumna.MONEDA),
            ColumnaReporte.de("ventasGravadas", "Ventas gravadas", TipoColumna.MONEDA),
            ColumnaReporte.de("ventasExentas", "Ventas exentas", TipoColumna.MONEDA),
            ColumnaReporte.de("iva", "IVA", TipoColumna.MONEDA),
            ColumnaReporte.de("total", "Total", TipoColumna.MONEDA),
            ColumnaReporte.de("ticketPromedio", "Ticket promedio", TipoColumna.MONEDA));

    private final ConsultasVentasBase base;
    private final NamedParameterJdbcTemplate jdbc;
    private final SucursalRepository sucursalRepository;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);
        List<OpcionParametro> sucursales = sucursalRepository.findAll().stream()
                .sorted(Comparator.comparing(Sucursal::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(s -> new OpcionParametro(String.valueOf(s.getId()), s.getNombre()))
                .toList();

        return new DefinicionReporte(
                CODIGO,
                "Ventas globales por período",
                "ventas-globales",
                CategoriaReporte.GENERAL,
                "Conocer el comportamiento total del negocio y comparar el desempeño entre períodos.",
                List.of(
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).toString(), hoy.toString()),
                        ParametroReporte.lista("agrupacion", "Agrupar por", true, AGRUPACION_DIA, List.of(
                                new OpcionParametro(AGRUPACION_DIA, "Día"),
                                new OpcionParametro(AGRUPACION_SEMANA, "Semana"),
                                new OpcionParametro(AGRUPACION_MES, "Mes"))),
                        ParametroReporte.lista("sucursalId", "Sucursal", false, null, sucursales).sinFiltro("Todas"),
                        ParametroReporte.lista("canal", "Canal", false, null, List.of(
                                new OpcionParametro(ConsultasVentasBase.TIPO_MOSTRADOR, "Mostrador"),
                                new OpcionParametro(ConsultasVentasBase.TIPO_EN_LINEA, "En línea")))),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate desde = parametros.fechaObligatoria("desde");
        LocalDate hasta = parametros.fechaObligatoria("hasta");
        String agrupacion = parametros.texto("agrupacion").orElse(AGRUPACION_DIA);

        ConsultaBase consulta = base.ventasNetas(new FiltroVentas(
                desde, hasta,
                parametros.texto("sucursalId").map(Integer::valueOf).orElse(null),
                parametros.texto("canal").orElse(null)));

        // El grano sale de una lista cerrada (no del usuario), por eso se puede escribir en el SQL.
        String grano = switch (agrupacion) {
            case AGRUPACION_SEMANA -> "week";
            case AGRUPACION_MES -> "month";
            default -> "day";
        };

        List<Map<String, Object>> filas = jdbc.query("""
                SELECT date_trunc('%s', v.fecha)::date                 AS inicio,
                       COUNT(*)                                         AS ventas,
                       COUNT(*) FILTER (WHERE v.tipo = 'MOSTRADOR')     AS ventas_mostrador,
                       COUNT(*) FILTER (WHERE v.tipo = 'EN_LINEA')      AS ventas_en_linea,
                       COALESCE(SUM(v.subtotal), 0)                     AS subtotal,
                       COALESCE(SUM(v.descuento), 0)                    AS descuentos,
                       COALESCE(SUM(v.ventas_gravadas), 0)              AS ventas_gravadas,
                       COALESCE(SUM(v.ventas_exentas), 0)               AS ventas_exentas,
                       COALESCE(SUM(v.iva), 0)                          AS iva,
                       COALESCE(SUM(v.total), 0)                        AS total
                """.formatted(grano) + consulta.desdeDondeSql() + " GROUP BY 1 ORDER BY 1",
                consulta.parametros(),
                (rs, n) -> fila(
                        etiquetaPeriodo(agrupacion, rs.getDate("inicio").toLocalDate(), desde, hasta),
                        rs.getLong("ventas"),
                        rs.getLong("ventas_mostrador"),
                        rs.getLong("ventas_en_linea"),
                        rs.getBigDecimal("subtotal"),
                        rs.getBigDecimal("descuentos"),
                        rs.getBigDecimal("ventas_gravadas"),
                        rs.getBigDecimal("ventas_exentas"),
                        rs.getBigDecimal("iva"),
                        rs.getBigDecimal("total")));

        return new DatosReporte(filas, totales(filas));
    }

    private Map<String, Object> totales(List<Map<String, Object>> filas) {

        long ventas = 0;
        long mostrador = 0;
        long enLinea = 0;
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuentos = BigDecimal.ZERO;
        BigDecimal gravadas = BigDecimal.ZERO;
        BigDecimal exentas = BigDecimal.ZERO;
        BigDecimal iva = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;

        for (Map<String, Object> f : filas) {
            ventas += (Long) f.get("ventas");
            mostrador += (Long) f.get("ventasMostrador");
            enLinea += (Long) f.get("ventasEnLinea");
            subtotal = subtotal.add((BigDecimal) f.get("subtotal"));
            descuentos = descuentos.add((BigDecimal) f.get("descuentos"));
            gravadas = gravadas.add((BigDecimal) f.get("ventasGravadas"));
            exentas = exentas.add((BigDecimal) f.get("ventasExentas"));
            iva = iva.add((BigDecimal) f.get("iva"));
            total = total.add((BigDecimal) f.get("total"));
        }
        // El ticket promedio global es total / ventas, no el promedio de los promedios.
        return fila("Totales", ventas, mostrador, enLinea, subtotal, descuentos, gravadas, exentas, iva, total);
    }

    private Map<String, Object> fila(String periodo, long ventas, long mostrador, long enLinea,
                                     BigDecimal subtotal, BigDecimal descuentos, BigDecimal gravadas,
                                     BigDecimal exentas, BigDecimal iva, BigDecimal total) {

        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("periodo", periodo);
        fila.put("ventas", ventas);
        fila.put("ventasMostrador", mostrador);
        fila.put("ventasEnLinea", enLinea);
        fila.put("subtotal", subtotal);
        fila.put("descuentos", descuentos);
        fila.put("ventasGravadas", gravadas);
        fila.put("ventasExentas", exentas);
        fila.put("iva", iva);
        fila.put("total", total);
        fila.put("ticketPromedio", ventas == 0
                ? BigDecimal.ZERO.setScale(2)
                : total.divide(BigDecimal.valueOf(ventas), 2, RoundingMode.HALF_UP));
        return fila;
    }

    /** Texto del periodo. Las semanas (lunes a domingo) se recortan al rango pedido. */
    static String etiquetaPeriodo(String agrupacion, LocalDate inicio, LocalDate desde, LocalDate hasta) {

        return switch (agrupacion) {
            case AGRUPACION_SEMANA -> {
                LocalDate fin = inicio.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
                LocalDate primero = inicio.isBefore(desde) ? desde : inicio;
                LocalDate ultimo = fin.isAfter(hasta) ? hasta : fin;
                yield "Semana " + inicio.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + ": "
                        + primero.format(FormateadorValores.FECHA) + " al "
                        + ultimo.format(FormateadorValores.FECHA);
            }
            case AGRUPACION_MES -> {
                String mes = MESES[inicio.getMonthValue() - 1];
                yield Character.toUpperCase(mes.charAt(0)) + mes.substring(1) + " " + inicio.getYear();
            }
            default -> inicio.format(FormateadorValores.FECHA);
        };
    }
}
