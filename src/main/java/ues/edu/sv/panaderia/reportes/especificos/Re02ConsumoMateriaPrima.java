package ues.edu.sv.panaderia.reportes.especificos;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RE-02 Consumo de materia prima por producto: desviaciones entre lo que la formula dice que se debia consumir y
 * lo que realmente salio del inventario.
 *
 * <ul>
 *   <li><b>Universo</b>: las ordenes de produccion TERMINADAS cuyo cierre cae en el periodo. El cierre es la fecha
 *       de las salidas de insumos que la orden descargo (la produccion mueve el inventario al terminar); si una
 *       orden no dejo salidas se usa la fecha de la orden.</li>
 *   <li><b>Consumo teorico</b>: por cada orden, cantidad de la formula de la orden x lotes x (1 + merma esperada
 *       de la formula / 100), redondeado a 3 decimales hacia arriba por insumo y orden (DD-11, igual que la
 *       explosion de materiales). La merma esperada es merma de proceso (DD-06) y ya esta incluida.</li>
 *   <li><b>Consumo real</b>: las salidas de inventario de materia prima cuyo motivo cita la orden
 *       ("Produccion #N de ..."), que son las que descarga la produccion al terminar.</li>
 *   <li><b>Desviacion</b> = real - teorico (positiva: se gasto de mas). El porcentaje es sobre el teorico y queda
 *       vacio cuando no habia consumo teorico. El costo de la desviacion usa el costo promedio al que salio el
 *       insumo; si no hubo consumo real, el ultimo costo registrado del insumo.</li>
 * </ul>
 *
 * <p>El sistema no versiona las formulas (DD-03 pendiente): el teorico usa la formula con la que se registro la
 * orden tal como esta hoy. Si la formula se edito despues de producir, la diferencia aparece como desviacion.</p>
 */
@Component
@RequiredArgsConstructor
public class Re02ConsumoMateriaPrima implements Reporte {

    public static final String CODIGO = "RE-02";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            // Pesos en puntos sobre 720 de ancho util (carta horizontal): ninguna palabra ni cifra se parte.
            ColumnaReporte.de("producto", "Producto", TipoColumna.TEXTO, 120),
            ColumnaReporte.de("insumo", "Insumo", TipoColumna.TEXTO, 130),
            ColumnaReporte.de("unidad", "Unidad", TipoColumna.TEXTO, 50),
            ColumnaReporte.de("consumoTeorico", "Consumo teórico", TipoColumna.CANTIDAD, 80),
            ColumnaReporte.de("consumoReal", "Consumo real", TipoColumna.CANTIDAD, 80),
            ColumnaReporte.de("desviacion", "Desviación", TipoColumna.CANTIDAD, 80),
            ColumnaReporte.de("desviacionPorcentaje", "Desviación %", TipoColumna.PORCENTAJE, 80),
            ColumnaReporte.de("costoDesviacion", "Costo de la desviación", TipoColumna.MONEDA, 100));

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);
        List<OpcionParametro> formulas = jdbc.query("""
                SELECT f.id, p.nombre AS producto, f.nombre AS formula
                FROM formulas f
                JOIN productos p ON p.id = f.producto_id
                ORDER BY LOWER(p.nombre), LOWER(f.nombre), f.id
                """, Map.of(),
                (rs, n) -> new OpcionParametro(String.valueOf(rs.getInt("id")),
                        rs.getString("producto") + " · " + rs.getString("formula")));

        return new DefinicionReporte(
                CODIGO,
                "Consumo de materia prima por producto",
                "consumo-materia-prima",
                CategoriaReporte.ESPECIFICO,
                "Detectar desviaciones entre el consumo teórico según la fórmula y el consumo real registrado. "
                        + "Considera las órdenes de producción terminadas en el período. El teórico es la fórmula "
                        + "de la orden por sus lotes, con la merma esperada; el real son las salidas de inventario "
                        + "que la producción descargó. Desviación positiva: se gastó más de lo que la fórmula "
                        + "prevé; su costo usa el costo promedio al que salió el insumo.",
                List.of(
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).toString(), hoy.toString()),
                        ParametroReporte.lista("formulaId", "Producto y fórmula", false, null, formulas)
                                .sinFiltro("Todos")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION),
                true,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        MapSqlParameterSource sql = new MapSqlParameterSource()
                .addValue("desde", parametros.fechaObligatoria("desde").atStartOfDay())
                .addValue("hastaExclusivo", parametros.fechaObligatoria("hasta").plusDays(1).atStartOfDay())
                .addValue("formulaId", parametros.texto("formulaId").map(Integer::valueOf).orElse(null));

        List<Consumo> consumos = jdbc.query("""
                WITH reales AS (
                    SELECT CAST(substring(m.motivo FROM '^Produccion #([0-9]+)( |$)') AS INTEGER) AS produccion_id,
                           i.materia_prima_id,
                           SUM(m.cantidad)                    AS cantidad,
                           SUM(m.cantidad * m.costo_final)    AS valor,
                           MIN(m.fecha)                       AS fecha
                    FROM movimientos_inventario m
                    JOIN inventario_materia_prima i ON i.id = m.inventario_id
                    WHERE m.tipo = 'SALIDA'
                      AND m.motivo ~ '^Produccion #[0-9]+( |$)'
                    GROUP BY 1, 2
                ),
                ordenes AS (
                    SELECT p.id, p.producto_id, p.formula_id, p.cantidad AS lotes, f.porcentaje_merma,
                           COALESCE((SELECT MIN(r.fecha) FROM reales r WHERE r.produccion_id = p.id), p.fecha) AS cierre
                    FROM producciones p
                    JOIN formulas f ON f.id = p.formula_id
                    WHERE p.estado = 'TERMINADO'
                      AND (CAST(:formulaId AS INTEGER) IS NULL OR p.formula_id = CAST(:formulaId AS INTEGER))
                ),
                en_periodo AS (
                    SELECT * FROM ordenes WHERE cierre >= :desde AND cierre < :hastaExclusivo
                ),
                movimientos AS (
                    SELECT o.producto_id, fd.materia_prima_id,
                           CEIL(fd.cantidad * o.lotes * (100 + o.porcentaje_merma) / 100 * 1000) / 1000 AS teorico,
                           0 AS consumo_real, 0 AS valor
                    FROM en_periodo o
                    JOIN formula_detalle fd ON fd.formula_id = o.formula_id
                    UNION ALL
                    SELECT o.producto_id, r.materia_prima_id, 0, r.cantidad, r.valor
                    FROM reales r
                    JOIN en_periodo o ON o.id = r.produccion_id
                ),
                ultimo_costo AS (
                    SELECT DISTINCT ON (i.materia_prima_id) i.materia_prima_id, m.costo_final
                    FROM movimientos_inventario m
                    JOIN inventario_materia_prima i ON i.id = m.inventario_id
                    ORDER BY i.materia_prima_id, m.fecha DESC, m.id DESC
                )
                SELECT pr.nombre                  AS producto,
                       mp.nombre                  AS insumo,
                       mp.unidad_medida           AS unidad,
                       SUM(mv.teorico)            AS teorico,
                       SUM(mv.consumo_real)      AS consumo_real,
                       SUM(mv.valor)              AS valor,
                       COALESCE(uc.costo_final, 0) AS ultimo_costo
                FROM movimientos mv
                JOIN productos pr ON pr.id = mv.producto_id
                JOIN materias_primas mp ON mp.id = mv.materia_prima_id
                LEFT JOIN ultimo_costo uc ON uc.materia_prima_id = mv.materia_prima_id
                GROUP BY pr.id, pr.nombre, mp.id, mp.nombre, mp.unidad_medida, uc.costo_final
                ORDER BY LOWER(pr.nombre), LOWER(mp.nombre)
                """,
                sql,
                (rs, n) -> new Consumo(
                        rs.getString("producto"),
                        rs.getString("insumo"),
                        rs.getString("unidad"),
                        rs.getBigDecimal("teorico"),
                        rs.getBigDecimal("consumo_real"),
                        rs.getBigDecimal("valor"),
                        rs.getBigDecimal("ultimo_costo")));

        List<Map<String, Object>> filas = new ArrayList<>();
        BigDecimal costoTotal = BigDecimal.ZERO;
        for (Consumo c : consumos) {
            BigDecimal desviacion = c.real().subtract(c.teorico());
            // Costo unitario al que salio el insumo; sin salidas, su ultimo costo registrado.
            BigDecimal costoUnitario = c.real().signum() > 0
                    ? c.valor().divide(c.real(), 6, RoundingMode.HALF_UP)
                    : c.ultimoCosto();
            BigDecimal costo = desviacion.multiply(costoUnitario).setScale(2, RoundingMode.HALF_UP);
            costoTotal = costoTotal.add(costo);

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("producto", c.producto());
            fila.put("insumo", c.insumo());
            fila.put("unidad", c.unidad());
            fila.put("consumoTeorico", c.teorico().setScale(3, RoundingMode.HALF_UP));
            fila.put("consumoReal", c.real().setScale(3, RoundingMode.HALF_UP));
            fila.put("desviacion", desviacion.setScale(3, RoundingMode.HALF_UP));
            fila.put("desviacionPorcentaje", c.teorico().signum() == 0
                    ? (desviacion.signum() == 0 ? BigDecimal.ZERO.setScale(2) : null)
                    : desviacion.multiply(BigDecimal.valueOf(100)).divide(c.teorico(), 2, RoundingMode.HALF_UP));
            fila.put("costoDesviacion", costo);
            filas.add(fila);
        }

        // Los insumos se miden en unidades distintas: solo el costo de la desviacion se puede sumar.
        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("producto", "Totales");
        totales.put("costoDesviacion", costoTotal);
        return new DatosReporte(filas, Filas.sinNulos(totales));
    }

    private record Consumo(String producto, String insumo, String unidad, BigDecimal teorico, BigDecimal real,
                           BigDecimal valor, BigDecimal ultimoCosto) {
    }
}
