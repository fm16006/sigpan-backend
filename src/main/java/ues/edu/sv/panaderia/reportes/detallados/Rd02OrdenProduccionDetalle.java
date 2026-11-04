package ues.edu.sv.panaderia.reportes.detallados;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.ProducionEstado;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.reportes.FormateadorValores;
import ues.edu.sv.panaderia.reportes.Reporte;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametroReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;
import ues.edu.sv.panaderia.service.ExplosionMaterialesService;
import ues.edu.sv.panaderia.service.ExplosionMaterialesService.InsumoRequerido;
import ues.edu.sv.panaderia.service.FormulaVersionService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * RD-02 Detalle de una orden de producción con la explosión de materiales: qué se planificó, qué insumos consumió
 * y cuál fue el rendimiento real frente al esperado.
 *
 * <p><b>Forma del resultado.</b> Como en RD-03, el encabezado de la orden (producto, fórmula, cantidades, rendimiento,
 * fechas, estado, costo) va como filas de sección al comienzo de la misma tabla y después, una fila por insumo. Una
 * plantilla propia solo habría cambiado el PDF; con filas de sección la pantalla, el PDF y el XLSX traen lo mismo
 * y el motor queda intacto.</p>
 *
 * <p><b>Cantidades.</b> {@code Receta} es la cantidad de la fórmula escalada por los lotes de la orden, sin merma;
 * {@code Teórica} es la explosión de materiales de la orden (con la merma esperada de proceso, redondeada hacia
 * arriba a 3 decimales: DD-11, la misma {@link ExplosionMaterialesService} que descuenta el inventario) con la
 * versión de la fórmula con que se confirmó la orden (DEF-23, HU-17);
 * {@code Consumida} es lo que quedó registrado al terminar la orden ({@code produccion_detalle}). La diferencia es
 * consumida menos teórica y la merma real es consumida frente a la receta (DD-06: merma de proceso).</p>
 *
 * <p><b>Costos (DD-03, DD-09).</b> Salen de los movimientos de salida que la orden registró al terminar, con el
 * costo promedio vigente en ese momento: nunca se recalculan con precios ni fórmula de hoy. La cantidad producida es
 * la obtenida que la orden guardó al terminar (HU-21); en las anteriores a V37, la entrada de producto terminado que
 * registró (cero mientras no se termina).</p>
 */
@Component
@RequiredArgsConstructor
public class Rd02OrdenProduccionDetalle implements Reporte {

    public static final String CODIGO = "RD-02";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("concepto", "Insumo / dato de la orden", TipoColumna.TEXTO, 9),
            ColumnaReporte.de("unidad", "Unidad", TipoColumna.TEXTO, 2),
            ColumnaReporte.de("receta", "Receta (sin merma)", TipoColumna.CANTIDAD, 3),
            ColumnaReporte.de("teorica", "Teórica (explosión)", TipoColumna.CANTIDAD, 3),
            ColumnaReporte.de("consumida", "Consumida real", TipoColumna.CANTIDAD, 3),
            ColumnaReporte.de("diferencia", "Diferencia", TipoColumna.CANTIDAD, 3),
            ColumnaReporte.de("mermaReal", "Merma real", TipoColumna.PORCENTAJE, 2),
            ColumnaReporte.de("costoUnitario", "Costo unitario", TipoColumna.CANTIDAD, 3),
            ColumnaReporte.de("costo", "Costo consumido", TipoColumna.MONEDA, 3));

    private final NamedParameterJdbcTemplate jdbc;
    private final FormulaRepository formulaRepository;
    private final ExplosionMaterialesService explosion;
    private final FormulaVersionService versionService;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {
        return new DefinicionReporte(
                CODIGO,
                "Detalle de orden de producción con explosión de materiales",
                "orden-produccion",
                CategoriaReporte.DETALLADO,
                "Verificar qué se planificó producir, qué insumos consumió y cuál fue el rendimiento real frente al esperado.",
                List.of(ParametroReporte.entero("numero", "Número de orden", true, null, 1, null)
                        .conAyuda("El número de la orden de producción (el que figura como «Producción #N» en los movimientos de inventario).")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.AUDITOR),
                true,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        int numero = parametros.entero("numero").orElseThrow();
        Map<String, Object> orden = orden(numero);
        boolean terminada = ProducionEstado.TERMINADO.name().equals(orden.get("estado"));
        BigDecimal lotes = BigDecimal.valueOf((Integer) orden.get("lotes"));

        Formula formula = versionService.formulaEnVersion(
                formulaRepository.findById((Integer) orden.get("formula_id")).orElseThrow(),
                (Integer) orden.get("formula_version"));
        List<InsumoRequerido> explosionOrden = explosion.calcular(formula, lotes);
        orden.put("formula", formula.getNombre());
        orden.put("cantidad_producida", formula.getCantidadProduccion());
        orden.put("porcentaje_merma", formula.getPorcentajeMerma());

        Map<Integer, BigDecimal> consumidas = consumidas(numero);
        Map<Integer, BigDecimal> valores = valoresConsumidos(numero);
        Map<Integer, Map<String, String>> insumos = new LinkedHashMap<>();

        // Los insumos de la explosión, y los que la orden consumió aunque la fórmula ya no los tenga.
        List<Integer> ids = new ArrayList<>();
        for (InsumoRequerido requerido : explosionOrden) {
            ids.add(requerido.materiaPrima().getId());
        }
        consumidas.keySet().stream().filter(id -> !ids.contains(id)).forEach(ids::add);
        nombresDe(ids).forEach(insumos::put);

        List<Map<String, Object>> detalle = new ArrayList<>();
        BigDecimal costoTotal = BigDecimal.ZERO;
        for (Integer id : ids) {
            InsumoRequerido esperado = explosionOrden.stream()
                    .filter(r -> r.materiaPrima().getId().equals(id)).findFirst().orElse(null);
            BigDecimal receta = esperado == null ? null : esperado.cantidadFormula();
            BigDecimal teorica = esperado == null ? null : esperado.cantidadRequerida();
            BigDecimal consumida = terminada ? consumidas.getOrDefault(id, BigDecimal.ZERO) : null;
            BigDecimal valor = terminada ? valores.get(id) : null;

            BigDecimal diferencia = consumida == null ? null : consumida.subtract(teorica == null ? BigDecimal.ZERO : teorica);
            BigDecimal mermaReal = consumida == null || receta == null || receta.signum() == 0 ? null
                    : consumida.subtract(receta).multiply(BigDecimal.valueOf(100))
                    .divide(receta, 2, RoundingMode.HALF_UP);
            BigDecimal costo = valor == null ? null : valor.setScale(2, RoundingMode.HALF_UP);
            BigDecimal costoUnitario = valor == null || consumida == null || consumida.signum() == 0 ? null
                    : valor.divide(consumida, 3, RoundingMode.HALF_UP);
            if (costo != null) {
                costoTotal = costoTotal.add(costo);
            }
            detalle.add(fila(insumos.get(id).get("nombre"), insumos.get(id).get("unidad"), receta, teorica, consumida,
                    diferencia, mermaReal, costoUnitario, costo));
        }

        BigDecimal producida = (BigDecimal) orden.get("producida");
        List<Map<String, Object>> filas = new ArrayList<>();
        encabezado(filas, orden, terminada, producida, costoTotal);
        filas.add(texto("Explosión de materiales (cantidad teórica frente a lo que se consumió)"));
        filas.addAll(detalle);

        Map<String, Object> totales = null;
        if (terminada) {
            totales = fila("Costo total consumido", null, null, null, null, null, null, null,
                    costoTotal.setScale(2, RoundingMode.HALF_UP));
            totales.values().removeIf(Objects::isNull);
        }
        return new DatosReporte(filas, totales);
    }

    // ------------------------------------------------------------------ encabezado

    private static void encabezado(List<Map<String, Object>> filas, Map<String, Object> o, boolean terminada,
                                   BigDecimal producida, BigDecimal costoTotal) {

        BigDecimal lotes = BigDecimal.valueOf((Integer) o.get("lotes"));
        BigDecimal porLote = (BigDecimal) o.get("cantidad_producida");
        BigDecimal planificada = lotes.multiply(porLote);
        String unidad = (String) o.get("unidad_venta");
        BigDecimal merma = (BigDecimal) o.get("porcentaje_merma");

        filas.add(texto("Orden de producción #" + o.get("id") + " · Estado: " + o.get("estado")));
        filas.add(texto("Producto: " + o.get("producto")));
        filas.add(texto("Fórmula: " + o.get("formula") + " (#" + o.get("formula_id") + ") · rinde " + cantidad(porLote)
                + " " + unidad + " por lote · merma esperada de proceso "
                + FormateadorValores.formatear(TipoColumna.PORCENTAJE, merma)));
        filas.add(texto("Cantidad planificada: " + cantidad(planificada) + " " + unidad
                + " (" + lotes.toPlainString() + (lotes.compareTo(BigDecimal.ONE) == 0 ? " lote" : " lotes") + " × "
                + cantidad(porLote) + ")"));
        filas.add(texto("Cantidad producida: " + cantidad(producida) + " " + unidad
                + (terminada ? "" : " (la orden no está terminada: no ha producido ni consumido)")));
        BigDecimal rendimiento = planificada.signum() == 0 ? BigDecimal.ZERO
                : producida.multiply(BigDecimal.valueOf(100)).divide(planificada, 2, RoundingMode.HALF_UP);
        filas.add(texto("Rendimiento: " + FormateadorValores.formatear(TipoColumna.PORCENTAJE, rendimiento)
                + " (producida frente a planificada)"));

        StringBuilder fechas = new StringBuilder("Fechas: registrada ")
                .append(((java.sql.Timestamp) o.get("fecha")).toLocalDateTime().format(FormateadorValores.FECHA_HORA))
                .append(" · planificada ")
                .append(((java.sql.Date) o.get("fecha_planificada")).toLocalDate().format(FormateadorValores.FECHA));
        if (o.get("terminada_en") != null) {
            fechas.append(" · terminada ")
                    .append(((LocalDateTime) o.get("terminada_en")).format(FormateadorValores.FECHA_HORA));
        }
        filas.add(texto(fechas.toString()));

        if (terminada) {
            String porUnidad = producida.signum() == 0 ? ""
                    : " · Costo por unidad producida: " + FormateadorValores.formatear(TipoColumna.MONEDA,
                    costoTotal.divide(producida, 2, RoundingMode.HALF_UP));
            filas.add(texto("Costo total de los insumos consumidos: "
                    + FormateadorValores.formatear(TipoColumna.MONEDA, costoTotal) + porUnidad));
        }
        if (o.get("comentario") != null && !((String) o.get("comentario")).isBlank()) {
            filas.add(texto("Comentario: " + o.get("comentario")));
        }
        filas.add(texto("Lo consumido y su costo son los que quedaron registrados al terminar la orden; no se "
                + "recalculan con la fórmula ni los precios de hoy (DD-03, DD-09)."));
    }

    // ------------------------------------------------------------------ consultas

    private Map<String, Object> orden(int numero) {

        List<Map<String, Object>> ordenes = jdbc.query("""
                SELECT pr.id, pr.cantidad AS lotes, pr.estado, pr.fecha, pr.fecha_planificada, pr.comentario,
                       p.nombre AS producto, p.unidad_venta,
                       f.id AS formula_id, pr.formula_version, f.nombre AS formula, f.cantidad_producida,
                       f.porcentaje_merma,
                       COALESCE(pr.cantidad_obtenida, (SELECT SUM(mp.cantidad) FROM movimientos_producto mp
                                 WHERE mp.tipo = 'ENTRADA' AND mp.motivo = 'Produccion #' || pr.id), 0) AS producida,
                       (SELECT MAX(mp.fecha) FROM movimientos_producto mp
                        WHERE mp.tipo = 'ENTRADA' AND mp.motivo = 'Produccion #' || pr.id) AS terminada_en
                FROM producciones pr
                JOIN productos p ON p.id = pr.producto_id
                JOIN formulas f ON f.id = pr.formula_id
                WHERE pr.id = :id
                """, new MapSqlParameterSource("id", numero), (rs, n) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            for (String columna : List.of("id", "lotes", "estado", "fecha", "fecha_planificada", "comentario", "producto",
                    "unidad_venta", "formula_id", "formula_version", "formula", "cantidad_producida", "porcentaje_merma",
                    "producida")) {
                m.put(columna, rs.getObject(columna));
            }
            java.sql.Timestamp terminada = rs.getTimestamp("terminada_en");
            m.put("terminada_en", terminada == null ? null : terminada.toLocalDateTime());
            return m;
        });
        if (ordenes.isEmpty()) {
            throw new RecursoNoEncontradoException("La orden de producción " + numero + " no existe.");
        }
        return ordenes.get(0);
    }

    /** Lo que la orden descargó al terminar: una fila de produccion_detalle por insumo. */
    private Map<Integer, BigDecimal> consumidas(int numero) {
        Map<Integer, BigDecimal> consumidas = new LinkedHashMap<>();
        jdbc.query("""
                SELECT materia_prima_id, SUM(cantidad) AS cantidad
                FROM produccion_detalle WHERE produccion_id = :id GROUP BY materia_prima_id ORDER BY materia_prima_id
                """, new MapSqlParameterSource("id", numero), rs -> {
            consumidas.put(rs.getInt("materia_prima_id"), rs.getBigDecimal("cantidad"));
        });
        return consumidas;
    }

    /** Valor de lo consumido: cantidad por el costo promedio con que salio cada insumo del inventario. */
    private Map<Integer, BigDecimal> valoresConsumidos(int numero) {
        Map<Integer, BigDecimal> valores = new LinkedHashMap<>();
        jdbc.query("""
                SELECT inv.materia_prima_id, SUM(m.cantidad * m.costo_inicial) AS valor
                FROM movimientos_inventario m
                JOIN inventario_materia_prima inv ON inv.id = m.inventario_id
                WHERE m.tipo = 'SALIDA' AND m.motivo LIKE 'Produccion #' || :id || ' de %'
                GROUP BY inv.materia_prima_id
                """, new MapSqlParameterSource("id", numero), rs -> {
            valores.put(rs.getInt("materia_prima_id"), rs.getBigDecimal("valor"));
        });
        return valores;
    }

    private Map<Integer, Map<String, String>> nombresDe(List<Integer> ids) {
        Map<Integer, Map<String, String>> nombres = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            return nombres;
        }
        Map<Integer, Map<String, String>> porId = new LinkedHashMap<>();
        jdbc.query("SELECT id, nombre, unidad_medida FROM materias_primas WHERE id IN (:ids)",
                new MapSqlParameterSource("ids", ids), rs -> {
                    porId.put(rs.getInt("id"), Map.of("nombre", rs.getString("nombre"),
                            "unidad", rs.getString("unidad_medida")));
                });
        for (Integer id : ids) {
            nombres.put(id, porId.getOrDefault(id, Map.of("nombre", "Insumo " + id, "unidad", "")));
        }
        return nombres;
    }

    // ------------------------------------------------------------------ filas

    private static String cantidad(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString();
    }

    private static Map<String, Object> texto(String concepto) {
        return fila(concepto, null, null, null, null, null, null, null, null);
    }

    private static Map<String, Object> fila(String concepto, String unidad, BigDecimal receta, BigDecimal teorica,
                                            BigDecimal consumida, BigDecimal diferencia, BigDecimal mermaReal,
                                            BigDecimal costoUnitario, BigDecimal costo) {
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("concepto", concepto);
        fila.put("unidad", unidad);
        fila.put("receta", receta);
        fila.put("teorica", teorica);
        fila.put("consumida", consumida);
        fila.put("diferencia", diferencia);
        fila.put("mermaReal", mermaReal);
        fila.put("costoUnitario", costoUnitario);
        fila.put("costo", costo);
        return fila;
    }
}
