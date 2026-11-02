package ues.edu.sv.panaderia.reportes.consulta;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Consultas base compartidas de ventas. UNA sola definicion de "venta neta":
 * <ul>
 *   <li>Ventas de MOSTRADOR que no estan anuladas ni canceladas (DD-01: conservan su fila y siguen visibles en
 *       la auditoria, RD-03, pero no cuentan en ninguna cifra de venta).</li>
 *   <li>Pedidos EN_LINEA y ENCARGO solo cuando estan ENTREGADO (DD-07): mientras estan PENDIENTE, EN_PREPARACION o LISTO
 *       son una reserva, no una venta; CANCELADO nunca cuenta.</li>
 * </ul>
 * La fecha que agrupa y filtra es siempre la de la venta ({@code ventas.fecha}, cuando se hizo el pedido),
 * no la de entrega. Todo reporte que hable de ventas debe partir de {@link #ventasNetas(FiltroVentas)} para
 * que los reportes sean consistentes entre si.
 */
@Component
public class ConsultasVentasBase {

    public static final String TIPO_MOSTRADOR = "MOSTRADOR";
    public static final String TIPO_EN_LINEA = "EN_LINEA";
    public static final String TIPO_ENCARGO = "ENCARGO";

    /** Tipos del canal en linea: el encargo es un pedido y cuenta en ese canal. */
    public static final List<String> TIPOS_PEDIDO = List.of(TIPO_EN_LINEA, TIPO_ENCARGO);

    /** Estados que sacan una venta de mostrador de las cifras: CANCELADO y ANULADA (DD-01). */
    public static final List<String> ESTADOS_ANULADOS = List.of("CANCELADO", "ANULADA");

    /** Unico estado en que un pedido en linea cuenta como venta (DD-07). */
    public static final String ESTADO_ENTREGADO = "ENTREGADO";

    private final NamedParameterJdbcTemplate jdbc;

    public ConsultasVentasBase(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Filtro comun de las ventas: periodo (ambos dias incluidos) y tipo (canal) opcional. */
    public record FiltroVentas(LocalDate desde, LocalDate hasta, String tipo) {
    }

    /** Fragmento {@code FROM ... WHERE ...} con sus parametros; el reporte le antepone su SELECT. */
    public record ConsultaBase(String desdeDondeSql, MapSqlParameterSource parametros) {
    }

    /** Totales de las ventas netas de un filtro. */
    public record ResumenVentas(long ventas, BigDecimal subtotal, BigDecimal descuento, BigDecimal ventasGravadas,
                                BigDecimal ventasExentas, BigDecimal iva, BigDecimal total) {
    }

    /** Las ventas netas ({@code ventas v}) del filtro. El alias de la tabla siempre es {@code v}. */
    public ConsultaBase ventasNetas(FiltroVentas filtro) {

        StringBuilder sql = new StringBuilder("""
                FROM ventas v
                WHERE ((v.tipo = 'MOSTRADOR' AND v.estado NOT IN (:estadosAnulados))
                       OR (v.tipo IN ('EN_LINEA', 'ENCARGO') AND v.estado = :estadoEntregado))
                  AND v.fecha >= :desde
                  AND v.fecha < :hastaExclusivo
                """);
        MapSqlParameterSource parametros = new MapSqlParameterSource()
                .addValue("estadosAnulados", ESTADOS_ANULADOS)
                .addValue("estadoEntregado", ESTADO_ENTREGADO)
                .addValue("desde", filtro.desde().atStartOfDay())
                .addValue("hastaExclusivo", filtro.hasta().plusDays(1).atStartOfDay());

        if (filtro.tipo() != null) {
            sql.append("  AND v.tipo IN (:tipos)\n");
            parametros.addValue("tipos", TIPO_EN_LINEA.equals(filtro.tipo()) ? TIPOS_PEDIDO : List.of(filtro.tipo()));
        }
        return new ConsultaBase(sql.toString(), parametros);
    }

    /** Cifras globales de las ventas netas: la referencia contra la que se verifica cualquier reporte de ventas. */
    public ResumenVentas resumen(FiltroVentas filtro) {

        ConsultaBase base = ventasNetas(filtro);
        return jdbc.queryForObject("""
                SELECT COUNT(*) AS ventas,
                       COALESCE(SUM(v.subtotal), 0)        AS subtotal,
                       COALESCE(SUM(v.descuento), 0)       AS descuento,
                       COALESCE(SUM(v.ventas_gravadas), 0) AS ventas_gravadas,
                       COALESCE(SUM(v.ventas_exentas), 0)  AS ventas_exentas,
                       COALESCE(SUM(v.iva), 0)             AS iva,
                       COALESCE(SUM(v.total), 0)           AS total
                """ + base.desdeDondeSql(), base.parametros(),
                (rs, fila) -> new ResumenVentas(
                        rs.getLong("ventas"),
                        rs.getBigDecimal("subtotal"),
                        rs.getBigDecimal("descuento"),
                        rs.getBigDecimal("ventas_gravadas"),
                        rs.getBigDecimal("ventas_exentas"),
                        rs.getBigDecimal("iva"),
                        rs.getBigDecimal("total")));
    }
}
