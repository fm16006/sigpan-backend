package ues.edu.sv.panaderia.reportes.sumarizados;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.reportes.Reporte;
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
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RS-02 Resumen de rotacion de inventario y mermas: identifica los insumos de baja rotacion y los productos con
 * mermas altas. Una fila por insumo y por producto terminado con movimiento o existencia en el periodo.
 *
 * <p>Todo sale del kardex (movimientos de inventario) y de las existencias actuales:</p>
 * <ul>
 *   <li><b>Existencia inicial y final</b>: la existencia actual menos lo que se movio despues de cada fecha, de modo
 *       que no depende de que el inventario haya empezado con movimientos.</li>
 *   <li><b>Consumo</b>: de un insumo, lo que salio a produccion (motivo "Produccion #n"); de un producto, lo
 *       vendido (motivo "Venta #n") menos lo devuelto por cancelacion de pedidos. Los traslados entre sucursales no
 *       son consumo ni merma.</li>
 *   <li><b>Merma de proceso</b> (DD-06): la parte del consumo de un insumo que corresponde al porcentaje de merma
 *       esperada de la formula de la orden (HU-18). Solo existe en insumos; esta incluida en el consumo.</li>
 *   <li><b>Merma de bodega</b> (DD-06): toda salida manual de inventario (ajuste) que no es produccion, venta ni
 *       traslado. El sistema no tiene un tipo de movimiento "merma" ni registro de mermas de producto terminado
 *       propio (la liquidacion por sobreproduccion, HU-28, es una regla de descuento, no un movimiento): lo que
 *       registra el bodeguero como salida manual, con su motivo, es lo que este reporte llama merma de bodega.</li>
 *   <li><b>Rotacion</b> = consumo / existencia promedio ((inicial + final) / 2); <b>dias de inventario</b> =
 *       dias del periodo / rotacion; <b>% de merma</b> = (merma de proceso + merma de bodega) /
 *       (consumo + merma de bodega).</li>
 * </ul>
 * Las cantidades se muestran con dos decimales (el calculo se hace con tres).
 */
@Component
@RequiredArgsConstructor
public class Rs02RotacionInventarioMermas implements Reporte {

    public static final String CODIGO = "RS-02";

    public static final int DIAS_BAJA_ROTACION_POR_DEFECTO = 30;

    static final String CLASE_INSUMO = "INSUMO";
    static final String CLASE_PRODUCTO = "PRODUCTO";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("tipo", "Tipo", TipoColumna.TEXTO, 3),
            ColumnaReporte.de("nombre", "Nombre", TipoColumna.TEXTO, 5),
            ColumnaReporte.de("unidad", "Unidad", TipoColumna.TEXTO, 2),
            ColumnaReporte.de("existenciaInicial", "Existencia inicial", TipoColumna.CANTIDAD),
            ColumnaReporte.de("existenciaFinal", "Existencia final", TipoColumna.CANTIDAD),
            ColumnaReporte.de("consumo", "Consumo", TipoColumna.CANTIDAD),
            ColumnaReporte.de("rotacion", "Rotación", TipoColumna.DECIMAL),
            ColumnaReporte.de("diasInventario", "Días de inventario", TipoColumna.DECIMAL),
            ColumnaReporte.de("mermaProceso", "Merma de proceso", TipoColumna.CANTIDAD),
            ColumnaReporte.de("mermaBodega", "Merma de bodega", TipoColumna.CANTIDAD),
            ColumnaReporte.de("porcentajeMerma", "% de merma", TipoColumna.PORCENTAJE),
            ColumnaReporte.de("bajaRotacion", "Baja rotación", TipoColumna.TEXTO, 2));

    private static final String SALIDAS_DE_PRODUCCION = "m.motivo LIKE 'Produccion #%'";
    private static final String SALIDAS_DE_VENTA = "m.motivo LIKE 'Venta #%'";

    /** Un movimiento solo es del periodo si ocurrio en el. */
    private static final String EN_EL_PERIODO = "m.fecha >= :desde AND m.fecha < :hastaExclusivo";

    private final NamedParameterJdbcTemplate jdbc;
    private final SucursalRepository sucursalRepository;
    private final Clock reloj;

    private record Item(String clase, String nombre, String unidad, BigDecimal inicial, BigDecimal fin,
                        BigDecimal consumo, BigDecimal mermaProceso, BigDecimal mermaBodega) {

        boolean tieneActividad() {
            return inicial.signum() != 0 || fin.signum() != 0 || consumo.signum() != 0
                    || mermaProceso.signum() != 0 || mermaBodega.signum() != 0;
        }
    }

    private record Fila(Item item, BigDecimal dias, boolean baja, Map<String, Object> valores) {
    }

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
                "Resumen de rotación de inventario y mermas",
                "rotacion-inventario-mermas",
                CategoriaReporte.SUMARIZADO,
                "Identificar los insumos de baja rotación y los productos que concentran la merma.",
                List.of(
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.minusDays(29).toString(), hoy.toString()),
                        ParametroReporte.lista("sucursalId", "Sucursal", false, null, sucursales).sinFiltro("Todas"),
                        ParametroReporte.entero("diasBajaRotacion", "Baja rotación desde (días de inventario)", true,
                                String.valueOf(DIAS_BAJA_ROTACION_POR_DEFECTO), 1, 3650)
                                .conAyuda("Se marca como baja rotación lo que no se consumió o tiene más días de "
                                        + "inventario que este valor.")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate desde = parametros.fechaObligatoria("desde");
        LocalDate hasta = parametros.fechaObligatoria("hasta");
        int umbral = parametros.entero("diasBajaRotacion").orElse(DIAS_BAJA_ROTACION_POR_DEFECTO);
        long diasPeriodo = ChronoUnit.DAYS.between(desde, hasta) + 1;

        MapSqlParameterSource sql = new MapSqlParameterSource()
                .addValue("desde", desde.atStartOfDay())
                .addValue("hastaExclusivo", hasta.plusDays(1).atStartOfDay());
        String filtroSucursal = "";
        if (parametros.texto("sucursalId").isPresent()) {
            filtroSucursal = " WHERE i.sucursal_id = :sucursalId";
            sql.addValue("sucursalId", Integer.valueOf(parametros.texto("sucursalId").get()));
        }

        List<Item> items = jdbc.query("""
                WITH inv AS (
                    SELECT 'INSUMO' AS clase, i.id AS inventario_id, i.materia_prima_id AS item_id, i.cantidad
                    FROM inventario_materia_prima i
                    {{FILTRO}}
                    UNION ALL
                    SELECT 'PRODUCTO', i.id, i.producto_id, i.cantidad
                    FROM inventario_producto i
                    {{FILTRO}}
                ),
                mov AS (
                    SELECT 'INSUMO' AS clase, m.inventario_id, m.tipo, m.cantidad, m.fecha,
                           COALESCE(m.motivo, '') AS motivo, COALESCE(m.documento, '') AS documento,
                           COALESCE(f.porcentaje_merma, 0) AS pct_merma
                    FROM movimientos_inventario m
                    LEFT JOIN producciones pr
                           ON pr.id = CASE WHEN m.motivo ~ '^Produccion #[0-9]+'
                                           THEN CAST(substring(m.motivo from '^Produccion #([0-9]+)') AS INTEGER) END
                    LEFT JOIN formulas f ON f.id = pr.formula_id
                    UNION ALL
                    SELECT 'PRODUCTO', m.inventario_id, m.tipo, m.cantidad, m.fecha,
                           COALESCE(m.motivo, ''), COALESCE(m.documento, ''), 0
                    FROM movimientos_producto m
                ),
                por_inventario AS (
                    SELECT inv.clase, inv.item_id, inv.inventario_id, inv.cantidad AS actual,
                           COALESCE(SUM(CASE WHEN m.tipo = 'ENTRADA' THEN m.cantidad ELSE -m.cantidad END)
                                    FILTER (WHERE m.fecha >= :desde), 0) AS neto_desde,
                           COALESCE(SUM(CASE WHEN m.tipo = 'ENTRADA' THEN m.cantidad ELSE -m.cantidad END)
                                    FILTER (WHERE m.fecha >= :hastaExclusivo), 0) AS neto_despues,
                           COALESCE(SUM(m.cantidad) FILTER (WHERE {{PERIODO}}
                                AND m.tipo = 'SALIDA'
                                AND ((m.clase = 'INSUMO' AND {{PRODUCCION}})
                                     OR (m.clase = 'PRODUCTO' AND {{VENTA}}))), 0) AS consumo_bruto,
                           COALESCE(SUM(m.cantidad) FILTER (WHERE {{PERIODO}}
                                AND m.clase = 'PRODUCTO' AND m.tipo = 'ENTRADA'
                                AND m.motivo LIKE 'Cancelacion del pedido #%'), 0) AS devoluciones,
                           COALESCE(SUM(m.cantidad - m.cantidad * 100 / (100 + m.pct_merma))
                                    FILTER (WHERE {{PERIODO}}
                                AND m.clase = 'INSUMO' AND m.tipo = 'SALIDA'
                                AND {{PRODUCCION}}), 0) AS merma_proceso,
                           COALESCE(SUM(m.cantidad) FILTER (WHERE {{PERIODO}}
                                AND m.tipo = 'SALIDA'
                                AND m.motivo NOT LIKE 'Produccion #%'
                                AND m.motivo NOT LIKE 'Venta #%'
                                AND m.motivo NOT LIKE 'Traslado %'
                                AND m.documento NOT LIKE 'TRA-%'), 0) AS merma_bodega
                    FROM inv
                    LEFT JOIN mov m ON m.clase = inv.clase AND m.inventario_id = inv.inventario_id
                    GROUP BY inv.clase, inv.item_id, inv.inventario_id, inv.cantidad
                )
                SELECT a.clase,
                       COALESCE(mp.nombre, pr.nombre)               AS nombre,
                       COALESCE(mp.unidad_medida, pr.unidad_venta)  AS unidad,
                       SUM(a.actual - a.neto_desde)                 AS inicial,
                       SUM(a.actual - a.neto_despues)               AS fin,
                       SUM(a.consumo_bruto - a.devoluciones)        AS consumo,
                       SUM(a.merma_proceso)                         AS merma_proceso,
                       SUM(a.merma_bodega)                          AS merma_bodega
                FROM por_inventario a
                LEFT JOIN materias_primas mp ON a.clase = 'INSUMO' AND mp.id = a.item_id
                LEFT JOIN productos pr ON a.clase = 'PRODUCTO' AND pr.id = a.item_id
                GROUP BY a.clase, a.item_id, mp.nombre, mp.unidad_medida, pr.nombre, pr.unidad_venta
                """
                .replace("{{FILTRO}}", filtroSucursal)
                .replace("{{PERIODO}}", EN_EL_PERIODO)
                .replace("{{PRODUCCION}}", SALIDAS_DE_PRODUCCION)
                .replace("{{VENTA}}", SALIDAS_DE_VENTA), sql,
                (rs, n) -> new Item(
                        rs.getString("clase"),
                        rs.getString("nombre"),
                        rs.getString("unidad"),
                        rs.getBigDecimal("inicial"),
                        rs.getBigDecimal("fin"),
                        rs.getBigDecimal("consumo"),
                        rs.getBigDecimal("merma_proceso"),
                        rs.getBigDecimal("merma_bodega")));

        List<Fila> filas = new ArrayList<>();
        for (Item item : items) {
            if (item.tieneActividad()) {
                filas.add(calcular(item, diasPeriodo, umbral));
            }
        }

        // Insumos primero y, dentro de cada tipo, lo de baja rotacion arriba (mas dias de inventario primero).
        filas.sort(Comparator
                .comparing((Fila f) -> CLASE_INSUMO.equals(f.item().clase()) ? 0 : 1)
                .thenComparing((Fila f) -> f.baja() ? 0 : 1)
                .thenComparing(Fila::dias, Comparator.nullsFirst(Comparator.reverseOrder()))
                .thenComparing(f -> f.item().nombre(), String.CASE_INSENSITIVE_ORDER));

        return new DatosReporte(filas.stream().map(Fila::valores).toList(), null);
    }

    private static Fila calcular(Item item, long diasPeriodo, int umbral) {

        BigDecimal promedio = item.inicial().add(item.fin()).divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
        BigDecimal rotacion = promedio.signum() > 0 && item.consumo().signum() > 0
                ? item.consumo().divide(promedio, 6, RoundingMode.HALF_UP) : null;
        BigDecimal dias = null;
        if (item.consumo().signum() > 0) {
            dias = promedio.multiply(BigDecimal.valueOf(diasPeriodo)).divide(item.consumo(), 2, RoundingMode.HALF_UP);
        }

        BigDecimal mermas = item.mermaProceso().add(item.mermaBodega());
        BigDecimal salidas = item.consumo().add(item.mermaBodega());
        BigDecimal porcentajeMerma = salidas.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                : mermas.multiply(BigDecimal.valueOf(100)).divide(salidas, 2, RoundingMode.HALF_UP);

        // Con existencia y sin consumo, o con mas dias de inventario que el umbral, el capital esta quieto.
        boolean baja = promedio.signum() > 0
                && (item.consumo().signum() <= 0 || dias.compareTo(BigDecimal.valueOf(umbral)) > 0);

        Map<String, Object> valores = new LinkedHashMap<>();
        valores.put("tipo", CLASE_INSUMO.equals(item.clase()) ? "Insumo" : "Producto terminado");
        valores.put("nombre", item.nombre());
        valores.put("unidad", item.unidad());
        valores.put("existenciaInicial", dos(item.inicial()));
        valores.put("existenciaFinal", dos(item.fin()));
        valores.put("consumo", dos(item.consumo()));
        valores.put("rotacion", rotacion == null ? null : dos(rotacion));
        valores.put("diasInventario", dias);
        valores.put("mermaProceso", dos(item.mermaProceso()));
        valores.put("mermaBodega", dos(item.mermaBodega()));
        valores.put("porcentajeMerma", porcentajeMerma);
        valores.put("bajaRotacion", baja ? "Sí" : "");
        return new Fila(item, dias, baja, valores);
    }

    private static BigDecimal dos(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
