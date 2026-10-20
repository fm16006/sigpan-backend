package ues.edu.sv.panaderia.reportes.especificos;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.Roles;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RE-01 Ventas por especialidad de producto: que lineas sostienen el negocio y cuales no justifican el espacio
 * de horno que ocupan.
 *
 * <p>Parte de las ventas netas de la capa base (mostrador sin anuladas, DD-01; pedidos en linea solo entregados,
 * DD-07), de modo que la suma de la venta neta de este reporte es exactamente {@code subtotal - descuento} de
 * RG-01 para el mismo periodo y canal. Una fila por producto, ordenada por especialidad (la que mas vende
 * primero) y, dentro de ella, por venta neta. Los productos elaborados activos sin ninguna venta en el periodo
 * aparecen en cero: son justamente los que no justifican el horno.</p>
 *
 * <p>La venta neta de una linea es lo que la linea guardo al venderse (precio por cantidad menos el descuento,
 * DD-09); no recalcula con precios vigentes. El margen estimado usa el costo promedio vigente del producto (ultimo
 * costo final de su kardex: costo de formula para los elaborados, costo promedio de compra para la reventa).
 * Los productos sin costo registrado no entran al margen.</p>
 */
@Component
@RequiredArgsConstructor
public class Re01VentasPorEspecialidad implements Reporte {

    public static final String CODIGO = "RE-01";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            // Pesos en puntos sobre 720 de ancho util (carta horizontal): ninguna palabra ni cifra se parte.
            ColumnaReporte.de("especialidad", "Especialidad", TipoColumna.TEXTO, 90),
            ColumnaReporte.de("producto", "Producto", TipoColumna.TEXTO, 150),
            ColumnaReporte.de("unidades", "Unidades vendidas", TipoColumna.ENTERO, 70),
            ColumnaReporte.de("ventaNeta", "Venta neta", TipoColumna.MONEDA, 80),
            ColumnaReporte.de("participacion", "Part. producto", TipoColumna.PORCENTAJE, 80),
            ColumnaReporte.de("participacionEspecialidad", "Part. especialidad", TipoColumna.PORCENTAJE, 90),
            ColumnaReporte.de("descuentos", "Descuentos", TipoColumna.MONEDA, 80),
            ColumnaReporte.de("margen", "Margen estimado", TipoColumna.MONEDA, 80));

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
        List<OpcionParametro> especialidades = Arrays.stream(Especialidad.values())
                .map(e -> new OpcionParametro(e.name(), etiqueta(e.name())))
                .toList();

        return new DefinicionReporte(
                CODIGO,
                "Ventas por especialidad de producto",
                "ventas-por-especialidad",
                CategoriaReporte.ESPECIFICO,
                "Identificar qué líneas sostienen el negocio y cuáles no justifican el espacio de horno que ocupan. "
                        + "Cuenta solo ventas netas (sin anuladas; pedidos en línea solo entregados). La venta neta es "
                        + "el importe de la línea menos su descuento; las participaciones se miden contra todo el "
                        + "negocio del período y canal, aunque filtres una especialidad. El margen estimado usa el costo promedio vigente "
                        + "de cada producto; los productos sin costo registrado no entran al margen. Los productos "
                        + "elaborados activos sin ventas aparecen en cero.",
                List.of(
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).toString(), hoy.toString()),
                        ParametroReporte.lista("especialidad", "Especialidad", false, null, especialidades)
                                .sinFiltro("Todas"),
                        ParametroReporte.lista("canal", "Canal", false, null, List.of(
                                new OpcionParametro(ConsultasVentasBase.TIPO_MOSTRADOR, "Mostrador"),
                                new OpcionParametro(ConsultasVentasBase.TIPO_EN_LINEA, "En línea")))),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION),
                true,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate desde = parametros.fechaObligatoria("desde");
        LocalDate hasta = parametros.fechaObligatoria("hasta");
        String especialidad = parametros.texto("especialidad").orElse(null);

        ConsultaBase consulta = base.ventasNetas(new FiltroVentas(
                desde, hasta, null, parametros.texto("canal").orElse(null)));

        List<Linea> lineas = jdbc.query("""
                WITH lineas AS (
                    SELECT d.producto_id,
                           SUM(d.cantidad)                AS unidades,
                           SUM(d.subtotal - d.descuento)  AS venta_neta,
                           SUM(d.descuento)               AS descuentos
                    FROM venta_detalle d
                    WHERE d.venta_id IN (SELECT v.id
                """ + consulta.desdeDondeSql() + """
                    )
                    GROUP BY d.producto_id
                ),
                costo AS (
                    SELECT DISTINCT ON (i.producto_id) i.producto_id, m.costo_final
                    FROM movimientos_producto m
                    JOIN inventario_producto i ON i.id = m.inventario_id
                    ORDER BY i.producto_id, m.fecha DESC, m.id DESC
                )
                SELECT p.especialidad,
                       p.nombre                              AS producto,
                       COALESCE(l.unidades, 0)               AS unidades,
                       COALESCE(l.venta_neta, 0)             AS venta_neta,
                       COALESCE(l.descuentos, 0)             AS descuentos,
                       CASE WHEN c.costo_final > 0
                            THEN COALESCE(l.venta_neta, 0) - COALESCE(l.unidades, 0) * c.costo_final
                       END                                   AS margen
                FROM productos p
                LEFT JOIN lineas l ON l.producto_id = p.id
                LEFT JOIN costo c ON c.producto_id = p.id
                WHERE (l.producto_id IS NOT NULL OR (p.activo AND p.tipo = 'ELABORADO'))
                """,
                consulta.parametros(),
                (rs, n) -> new Linea(
                        rs.getString("especialidad"),
                        rs.getString("producto"),
                        rs.getLong("unidades"),
                        rs.getBigDecimal("venta_neta"),
                        rs.getBigDecimal("descuentos"),
                        rs.getBigDecimal("margen")));

        // Las participaciones se miden contra todo el negocio del periodo y canal: el filtro de especialidad solo
        // reduce las filas que se muestran, no el denominador.
        BigDecimal totalNeto = lineas.stream().map(Linea::ventaNeta).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, BigDecimal> netoPorEspecialidad = new LinkedHashMap<>();
        for (Linea linea : lineas) {
            netoPorEspecialidad.merge(linea.especialidad(), linea.ventaNeta(), BigDecimal::add);
        }

        List<Linea> ordenadas = new ArrayList<>(lineas.stream()
                .filter(l -> especialidad == null || especialidad.equals(l.especialidad()))
                .toList());
        ordenadas.sort(Comparator
                .comparing((Linea l) -> netoPorEspecialidad.get(l.especialidad())).reversed()
                .thenComparing(Linea::especialidad)
                .thenComparing(Comparator.comparing(Linea::ventaNeta).reversed())
                .thenComparing(Linea::producto, String.CASE_INSENSITIVE_ORDER));

        List<Map<String, Object>> filas = new ArrayList<>();
        long unidades = 0;
        BigDecimal netoMostrado = BigDecimal.ZERO;
        BigDecimal descuentos = BigDecimal.ZERO;
        BigDecimal margen = null;
        for (Linea l : ordenadas) {
            filas.add(fila(etiqueta(l.especialidad()), l.producto(), l.unidades(), l.ventaNeta(),
                    porcentaje(l.ventaNeta(), totalNeto),
                    porcentaje(netoPorEspecialidad.get(l.especialidad()), totalNeto),
                    l.descuentos(), l.margen()));
            unidades += l.unidades();
            netoMostrado = netoMostrado.add(l.ventaNeta());
            descuentos = descuentos.add(l.descuentos());
            if (l.margen() != null) {
                margen = margen == null ? l.margen() : margen.add(l.margen());
            }
        }

        Map<String, Object> totales = fila("Totales", null, unidades, netoMostrado,
                porcentaje(netoMostrado, totalNeto), porcentaje(netoMostrado, totalNeto), descuentos, margen);
        return new DatosReporte(filas, Filas.sinNulos(totales));
    }

    private static Map<String, Object> fila(String especialidad, String producto, long unidades,
                                            BigDecimal ventaNeta, BigDecimal participacion,
                                            BigDecimal participacionEspecialidad, BigDecimal descuentos,
                                            BigDecimal margen) {
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("especialidad", especialidad);
        fila.put("producto", producto);
        fila.put("unidades", unidades);
        fila.put("ventaNeta", ventaNeta);
        fila.put("participacion", participacion);
        fila.put("participacionEspecialidad", participacionEspecialidad);
        fila.put("descuentos", descuentos);
        fila.put("margen", margen);
        return fila;
    }

    /** Parte de {@code total} en porcentaje con dos decimales; cero si no hubo ventas. */
    private static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        if (total.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return parte.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP);
    }

    /** PAN_FRANCES -> "Pan francés". */
    static String etiqueta(String especialidad) {
        return switch (especialidad) {
            case "PAN_FRANCES" -> "Pan francés";
            case "PAN_DULCE" -> "Pan dulce";
            case "REPOSTERIA" -> "Repostería";
            case "PASTELERIA" -> "Pastelería";
            case "BOCADILLOS" -> "Bocadillos";
            default -> especialidad;
        };
    }

    private record Linea(String especialidad, String producto, long unidades, BigDecimal ventaNeta,
                         BigDecimal descuentos, BigDecimal margen) {
    }
}
