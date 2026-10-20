package ues.edu.sv.panaderia.reportes.especificos;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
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
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * RE-04 Efectividad de una promocion: si genero volumen incremental o solo cedio margen sobre ventas que
 * igualmente habrian ocurrido.
 *
 * <p>Parte de las ventas netas de la capa base (DD-01, DD-07) y de lo que cada linea guardo al venderse
 * (precio, descuento y regla aplicada, DD-04 y DD-09), sin recalcular nada:</p>
 * <ul>
 *   <li><b>Productos alcanzados</b>: los que cubre la promocion segun su alcance (HU-64): todos, las categorias
 *       elegidas o los productos elegidos; mas cualquier producto que en el periodo haya vendido con la regla
 *       {@code PROMOCION:id}, aunque el alcance se haya editado despues.</li>
 *   <li><b>Con promocion</b>: lineas con {@code regla_aplicada = 'PROMOCION:id'}. <b>Sin promocion</b>: el resto
 *       de las lineas de los mismos productos (sin descuento o con otra regla: combo, escala u otra promocion).</li>
 *   <li><b>Periodo anterior</b>: el tramo de igual duracion inmediatamente antes del consultado. Cada fila se
 *       compara con los mismos dias desplazados esa duracion hacia atras, de modo que la suma de las filas da
 *       exactamente el total del periodo anterior.</li>
 * </ul>
 * <p>Como leerlo: si las unidades de los productos alcanzados (con + sin promocion) suben frente al periodo
 * anterior y la venta neta de esos productos tambien, la promocion trajo volumen. Si las unidades no suben (o
 * la venta neta baja) mientras el descuento otorgado es alto, la promocion solo cedio margen. La variacion es
 * una estimacion: no separa estacionalidad ni otros factores.</p>
 */
@Component
@RequiredArgsConstructor
public class Re04EfectividadPromocion implements Reporte {

    public static final String CODIGO = "RE-04";

    public static final String AGRUPACION_DIA = "DIA";
    public static final String AGRUPACION_SEMANA = "SEMANA";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            // Pesos en puntos sobre 720 de ancho util (carta horizontal): ninguna palabra ni cifra se parte.
            ColumnaReporte.de("periodo", "Período", TipoColumna.TEXTO, 76),
            ColumnaReporte.de("unidadesPromo", "Uds. con promo", TipoColumna.ENTERO, 54),
            ColumnaReporte.de("unidadesSinPromo", "Uds. sin promo", TipoColumna.ENTERO, 54),
            ColumnaReporte.de("ventasBrutas", "Bruto con promo", TipoColumna.MONEDA, 62),
            ColumnaReporte.de("descuento", "Descuento", TipoColumna.MONEDA, 62),
            ColumnaReporte.de("ventaNetaPromo", "Neto con promo", TipoColumna.MONEDA, 62),
            ColumnaReporte.de("ventaAlcanzados", "Neto alcanzados", TipoColumna.MONEDA, 62),
            ColumnaReporte.de("unidadesAnterior", "Uds. anteriores", TipoColumna.ENTERO, 62),
            ColumnaReporte.de("ventaAnterior", "Venta anterior", TipoColumna.MONEDA, 62),
            ColumnaReporte.de("variacionUnidades", "Var. uds.", TipoColumna.ENTERO, 46),
            ColumnaReporte.de("variacionUnidadesPorcentaje", "Var. uds. %", TipoColumna.PORCENTAJE, 56),
            ColumnaReporte.de("variacionVenta", "Var. venta", TipoColumna.MONEDA, 62));

    private final NamedParameterJdbcTemplate jdbc;
    private final ConsultasVentasBase base;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);
        List<OpcionParametro> promociones = jdbc.query("""
                SELECT id, nombre, fecha_inicio, fecha_fin, activo
                FROM promociones
                ORDER BY fecha_inicio DESC, LOWER(nombre), id
                """, Map.of(),
                (rs, n) -> new OpcionParametro(String.valueOf(rs.getInt("id")),
                        rs.getString("nombre") + " ("
                                + rs.getDate("fecha_inicio").toLocalDate().format(FormateadorValores.FECHA) + " – "
                                + rs.getDate("fecha_fin").toLocalDate().format(FormateadorValores.FECHA)
                                + (rs.getBoolean("activo") ? "" : ", inactiva") + ")"));

        return new DefinicionReporte(
                CODIGO,
                "Efectividad de una promoción",
                "efectividad-promocion",
                CategoriaReporte.ESPECIFICO,
                "Determinar si una promoción generó volumen incremental o solo cedió margen sobre ventas que igual "
                        + "habrían ocurrido. Compara los productos que la promoción alcanza (según su alcance) con el "
                        + "período anterior de igual duración. Si las unidades y la venta neta de esos productos suben "
                        + "frente al período anterior, hubo volumen incremental; si no suben mientras el descuento "
                        + "otorgado es alto, solo se cedió margen. Es una estimación: no separa la estacionalidad. "
                        + "Columnas: «con promo» son las líneas vendidas con esta promoción y «sin promo» las demás "
                        + "de los mismos productos; «neto alcanzados» es la venta neta de todos esos productos; "
                        + "«anteriores» y «Var.» comparan con el período anterior de igual duración.",
                List.of(
                        ParametroReporte.lista("promocionId", "Promoción", true, null, promociones)
                                .conAyuda("Elegí la promoción a evaluar; incluye las vencidas e inactivas."),
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).toString(), hoy.toString()),
                        ParametroReporte.lista("agrupacion", "Agrupar por", true, AGRUPACION_SEMANA, List.of(
                                new OpcionParametro(AGRUPACION_DIA, "Día"),
                                new OpcionParametro(AGRUPACION_SEMANA, "Semana")))
                                .conAyuda("El período anterior mide lo mismo que el consultado y termina justo antes.")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate desde = parametros.fechaObligatoria("desde");
        LocalDate hasta = parametros.fechaObligatoria("hasta");
        String agrupacion = parametros.texto("agrupacion").orElse(AGRUPACION_SEMANA);
        int promocionId = Integer.parseInt(parametros.texto("promocionId").orElseThrow());

        long dias = ChronoUnit.DAYS.between(desde, hasta) + 1;
        LocalDate desdeAnterior = desde.minusDays(dias);

        ConsultaBase consulta = base.ventasNetas(new FiltroVentas(desdeAnterior, hasta, null, null));
        MapSqlParameterSource sql = consulta.parametros()
                .addValue("promocionId", promocionId)
                .addValue("regla", "PROMOCION:" + promocionId);

        // Un renglon por dia (del periodo anterior y del actual): se reparte en filas del reporte en Java.
        Map<LocalDate, Dia> porDia = new TreeMap<>();
        jdbc.query("""
                SELECT CAST(vd.fecha AS DATE) AS dia,
                       COALESCE(SUM(d.cantidad) FILTER (WHERE d.regla_aplicada = :regla), 0)                AS unidades_promo,
                       COALESCE(SUM(d.cantidad) FILTER (WHERE d.regla_aplicada IS DISTINCT FROM :regla), 0) AS unidades_sin,
                       COALESCE(SUM(d.subtotal) FILTER (WHERE d.regla_aplicada = :regla), 0)                AS brutas,
                       COALESCE(SUM(d.descuento) FILTER (WHERE d.regla_aplicada = :regla), 0)               AS descuento,
                       COALESCE(SUM(d.subtotal - d.descuento) FILTER (WHERE d.regla_aplicada = :regla), 0)  AS neta_promo,
                       COALESCE(SUM(d.subtotal - d.descuento), 0)                                           AS neta_alcanzados
                FROM venta_detalle d
                JOIN ventas vd ON vd.id = d.venta_id
                WHERE d.venta_id IN (SELECT v.id
                """ + consulta.desdeDondeSql() + """
                )
                  AND (d.regla_aplicada = :regla
                       OR d.producto_id IN (
                            SELECT p.id
                            FROM productos p
                            JOIN promociones pr ON pr.id = :promocionId
                            WHERE pr.alcance = 'TODOS'
                               OR (pr.alcance = 'CATEGORIAS' AND p.categoria_id IN (
                                      SELECT pc.categoria_id FROM promocion_categoria pc
                                      WHERE pc.promocion_id = pr.id))
                               OR (pr.alcance = 'PRODUCTOS' AND p.id IN (
                                      SELECT pp.producto_id FROM promocion_producto pp
                                      WHERE pp.promocion_id = pr.id))))
                GROUP BY 1
                """,
                sql,
                rs -> {
                    porDia.put(rs.getDate("dia").toLocalDate(), new Dia(
                            rs.getLong("unidades_promo"),
                            rs.getLong("unidades_sin"),
                            rs.getBigDecimal("brutas"),
                            rs.getBigDecimal("descuento"),
                            rs.getBigDecimal("neta_promo"),
                            rs.getBigDecimal("neta_alcanzados")));
                });

        List<Map<String, Object>> filas = new ArrayList<>();
        Acumulado total = new Acumulado();
        Acumulado anteriorTotal = new Acumulado();

        LocalDate inicio = desde;
        while (!inicio.isAfter(hasta)) {
            LocalDate fin = AGRUPACION_DIA.equals(agrupacion)
                    ? inicio
                    : minimo(inicio.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)), hasta);

            Acumulado actual = new Acumulado();
            Acumulado anterior = new Acumulado();
            for (LocalDate dia = inicio; !dia.isAfter(fin); dia = dia.plusDays(1)) {
                actual.sumar(porDia.get(dia));
                anterior.sumar(porDia.get(dia.minusDays(dias)));
            }
            filas.add(fila(etiqueta(agrupacion, inicio, fin), actual, anterior));
            total.sumar(actual);
            anteriorTotal.sumar(anterior);
            inicio = fin.plusDays(1);
        }

        return new DatosReporte(filas, Filas.sinNulos(fila("Totales", total, anteriorTotal)));
    }

    private static Map<String, Object> fila(String periodo, Acumulado actual, Acumulado anterior) {

        long unidadesActual = actual.unidadesTotales();
        long unidadesAnterior = anterior.unidadesTotales();
        long variacionUnidades = unidadesActual - unidadesAnterior;

        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("periodo", periodo);
        fila.put("unidadesPromo", actual.unidadesPromo);
        fila.put("unidadesSinPromo", actual.unidadesSin);
        fila.put("ventasBrutas", actual.brutas);
        fila.put("descuento", actual.descuento);
        fila.put("ventaNetaPromo", actual.netaPromo);
        fila.put("ventaAlcanzados", actual.ventaAlcanzados);
        fila.put("unidadesAnterior", unidadesAnterior);
        fila.put("ventaAnterior", anterior.ventaAlcanzados);
        fila.put("variacionUnidades", variacionUnidades);
        fila.put("variacionUnidadesPorcentaje", unidadesAnterior == 0 ? null
                : BigDecimal.valueOf(variacionUnidades).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(unidadesAnterior), 2, RoundingMode.HALF_UP));
        fila.put("variacionVenta", actual.ventaAlcanzados.subtract(anterior.ventaAlcanzados));
        return fila;
    }

    private static LocalDate minimo(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    /** Las semanas (lunes a domingo) se recortan al rango pedido. */
    private static String etiqueta(String agrupacion, LocalDate inicio, LocalDate fin) {
        if (AGRUPACION_DIA.equals(agrupacion)) {
            return inicio.format(FormateadorValores.FECHA);
        }
        return "Semana " + inicio.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + ": "
                + inicio.format(FormateadorValores.FECHA) + " al " + fin.format(FormateadorValores.FECHA);
    }

    private record Dia(long unidadesPromo, long unidadesSin, BigDecimal brutas, BigDecimal descuento,
                       BigDecimal netaPromo, BigDecimal ventaAlcanzados) {
    }

    /** Suma de dias de un tramo. Para el periodo anterior solo importan unidades y venta de los alcanzados. */
    private static final class Acumulado {
        long unidadesPromo;
        long unidadesSin;
        BigDecimal brutas = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        BigDecimal netaPromo = BigDecimal.ZERO;
        BigDecimal ventaAlcanzados = BigDecimal.ZERO;

        void sumar(Acumulado otro) {
            unidadesPromo += otro.unidadesPromo;
            unidadesSin += otro.unidadesSin;
            brutas = brutas.add(otro.brutas);
            descuento = descuento.add(otro.descuento);
            netaPromo = netaPromo.add(otro.netaPromo);
            ventaAlcanzados = ventaAlcanzados.add(otro.ventaAlcanzados);
        }

        void sumar(Dia dia) {
            if (dia == null) {
                return;
            }
            unidadesPromo += dia.unidadesPromo();
            unidadesSin += dia.unidadesSin();
            brutas = brutas.add(dia.brutas());
            descuento = descuento.add(dia.descuento());
            netaPromo = netaPromo.add(dia.netaPromo());
            ventaAlcanzados = ventaAlcanzados.add(dia.ventaAlcanzados());
        }

        long unidadesTotales() {
            return unidadesPromo + unidadesSin;
        }
    }
}
