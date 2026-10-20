package ues.edu.sv.panaderia.reportes.detallados;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * RD-01 Kárdex detallado de un insumo: cada movimiento del insumo, uno por uno, con su saldo acumulado.
 *
 * <p>El saldo sigue EXACTAMENTE la regla de la pantalla de kárdex del insumo (ficha del insumo, pestaña
 * Movimientos): orden por fecha e id, entrada suma y salida resta, y el saldo se ancla a la existencia actual
 * ({@code existencia - suma de todos los movimientos} es el punto de partida), de modo que cuadra aunque falten
 * movimientos antiguos. Con una sucursal elegida todo se limita a ella; sin sucursal es el total del negocio.
 * La primera fila es el saldo inicial: la existencia justo antes del comienzo del rango.</p>
 *
 * <p>Costo unitario: el de la entrada, o el costo promedio vigente en una salida (lo que guarda el movimiento,
 * escala 3). Valor del movimiento = cantidad x costo unitario, positivo en entradas y negativo en salidas.</p>
 */
@Component
@RequiredArgsConstructor
public class Rd01KardexDetallado implements Reporte {

    public static final String CODIGO = "RD-01";

    private static final String ENTRADA = "ENTRADA";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("fecha", "Fecha y hora", TipoColumna.FECHA_HORA, 7),
            ColumnaReporte.de("sucursal", "Sucursal", TipoColumna.TEXTO, 4),
            ColumnaReporte.de("tipo", "Tipo", TipoColumna.TEXTO, 4),
            ColumnaReporte.de("origen", "Documento / origen", TipoColumna.TEXTO, 7),
            ColumnaReporte.de("entrada", "Entrada", TipoColumna.CANTIDAD, 4),
            ColumnaReporte.de("salida", "Salida", TipoColumna.CANTIDAD, 4),
            ColumnaReporte.de("saldo", "Saldo", TipoColumna.CANTIDAD, 4),
            ColumnaReporte.de("costoUnitario", "Costo unitario", TipoColumna.CANTIDAD, 4),
            ColumnaReporte.de("costoPromedio", "Costo promedio", TipoColumna.CANTIDAD, 4),
            ColumnaReporte.de("valor", "Valor del movimiento", TipoColumna.MONEDA, 5),
            ColumnaReporte.de("usuario", "Usuario", TipoColumna.TEXTO, 4));

    /** Movimientos del insumo (y de la sucursal, si se pidió) con su delta; la existencia actual ancla el saldo. */
    private static final String BASE = """
            WITH mov AS (
                SELECT m.id, m.fecha, m.tipo, m.cantidad, m.motivo, m.documento, m.costo_inicial, m.costo_final,
                       m.sucursal_id, m.usuario_id,
                       CASE WHEN m.tipo = 'ENTRADA' THEN m.cantidad ELSE -m.cantidad END AS delta
                FROM movimientos_inventario m
                JOIN inventario_materia_prima i ON i.id = m.inventario_id
                WHERE i.materia_prima_id = :materiaPrimaId
                  AND (CAST(:sucursalId AS INTEGER) IS NULL OR m.sucursal_id = :sucursalId)
            ),
            existencia AS (
                SELECT COALESCE(SUM(i.cantidad), 0) AS cantidad
                FROM inventario_materia_prima i
                WHERE i.materia_prima_id = :materiaPrimaId
                  AND (CAST(:sucursalId AS INTEGER) IS NULL OR i.sucursal_id = :sucursalId)
            )
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final SucursalRepository sucursalRepository;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);
        List<OpcionParametro> insumos = materiaPrimaRepository.findAll().stream()
                .sorted(Comparator.comparing(MateriaPrima::getNombre, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(MateriaPrima::getId))
                .map(m -> new OpcionParametro(String.valueOf(m.getId()), m.getNombre()
                        + " (" + m.getUnidadMedida() + ")" + (Boolean.FALSE.equals(m.getActivo()) ? " — inactivo" : "")))
                .toList();
        List<OpcionParametro> sucursales = sucursalRepository.findAll().stream()
                .sorted(Comparator.comparing(Sucursal::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(s -> new OpcionParametro(String.valueOf(s.getId()), s.getNombre()))
                .toList();

        return new DefinicionReporte(
                CODIGO,
                "Kárdex detallado de un insumo",
                "kardex-detallado",
                CategoriaReporte.DETALLADO,
                "Rastrear movimiento a movimiento el origen de una diferencia de inventario.",
                List.of(
                        ParametroReporte.lista("materiaPrimaId", "Insumo", true, null, insumos),
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).toString(), hoy.toString()),
                        ParametroReporte.lista("sucursalId", "Sucursal", false, null, sucursales).sinFiltro("Todas")
                                .conAyuda("Sin elegir, el saldo es el total del negocio, igual que en la ficha del insumo.")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO),
                true,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate desde = parametros.fechaObligatoria("desde");
        LocalDate hasta = parametros.fechaObligatoria("hasta");
        MapSqlParameterSource sql = new MapSqlParameterSource()
                .addValue("materiaPrimaId", Integer.valueOf(parametros.texto("materiaPrimaId").orElseThrow()))
                .addValue("sucursalId", parametros.texto("sucursalId").map(Integer::valueOf).orElse(null))
                .addValue("desde", desde.atStartOfDay())
                .addValue("hastaExclusivo", hasta.plusDays(1).atStartOfDay());

        BigDecimal saldoInicial = jdbc.queryForObject(BASE + """
                SELECT (SELECT cantidad FROM existencia) - COALESCE(SUM(delta), 0)
                       + COALESCE(SUM(delta) FILTER (WHERE fecha < :desde), 0)
                FROM mov
                """, sql, BigDecimal.class);

        List<Map<String, Object>> filas = new ArrayList<>();
        filas.add(filaSaldoInicial(desde.atStartOfDay(), saldoInicial));

        filas.addAll(jdbc.query(BASE + """
                , acumulado AS (
                    SELECT mov.*,
                           (SELECT cantidad FROM existencia) - SUM(delta) OVER ()
                               + SUM(delta) OVER (ORDER BY fecha, id) AS saldo
                    FROM mov
                )
                SELECT a.id, a.fecha, a.tipo, a.cantidad, a.motivo, a.documento, a.costo_inicial, a.costo_final,
                       a.saldo, s.nombre AS sucursal, u.nombre AS usuario
                FROM acumulado a
                JOIN sucursales s ON s.id = a.sucursal_id
                LEFT JOIN usuarios u ON u.id = a.usuario_id
                WHERE a.fecha >= :desde AND a.fecha < :hastaExclusivo
                ORDER BY a.fecha, a.id
                """, sql, (rs, n) -> {
            boolean entrada = ENTRADA.equals(rs.getString("tipo"));
            BigDecimal cantidad = rs.getBigDecimal("cantidad");
            BigDecimal costoUnitario = rs.getBigDecimal("costo_inicial");
            BigDecimal valor = cantidad.multiply(costoUnitario).setScale(2, RoundingMode.HALF_UP);

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("fecha", rs.getTimestamp("fecha").toLocalDateTime());
            fila.put("sucursal", rs.getString("sucursal"));
            fila.put("tipo", tipoDe(rs.getString("motivo")));
            fila.put("origen", origenDe(rs.getString("documento"), rs.getString("motivo")));
            fila.put("entrada", entrada ? cantidad : null);
            fila.put("salida", entrada ? null : cantidad);
            fila.put("saldo", rs.getBigDecimal("saldo"));
            fila.put("costoUnitario", costoUnitario);
            fila.put("costoPromedio", rs.getBigDecimal("costo_final"));
            fila.put("valor", entrada ? valor : valor.negate());
            fila.put("usuario", rs.getString("usuario"));
            return fila;
        }));

        return new DatosReporte(filas, totales(filas));
    }

    private static Map<String, Object> filaSaldoInicial(LocalDateTime inicio, BigDecimal saldo) {
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("fecha", inicio);
        fila.put("sucursal", null);
        fila.put("tipo", "Saldo inicial");
        fila.put("origen", "Existencia al comienzo del rango");
        fila.put("entrada", null);
        fila.put("salida", null);
        fila.put("saldo", saldo);
        fila.put("costoUnitario", null);
        fila.put("costoPromedio", null);
        fila.put("valor", null);
        fila.put("usuario", null);
        return fila;
    }

    /** Entradas, salidas y valor neto del rango; el saldo es el final (el de la ultima fila). */
    private static Map<String, Object> totales(List<Map<String, Object>> filas) {

        BigDecimal entradas = BigDecimal.ZERO;
        BigDecimal salidas = BigDecimal.ZERO;
        BigDecimal valor = BigDecimal.ZERO;
        for (Map<String, Object> fila : filas) {
            entradas = entradas.add(sumando(fila, "entrada"));
            salidas = salidas.add(sumando(fila, "salida"));
            valor = valor.add(sumando(fila, "valor"));
        }
        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("tipo", "Totales del rango");
        totales.put("entrada", entradas);
        totales.put("salida", salidas);
        totales.put("saldo", filas.get(filas.size() - 1).get("saldo"));
        totales.put("valor", valor.setScale(2, RoundingMode.HALF_UP));
        return totales;
    }

    private static BigDecimal sumando(Map<String, Object> fila, String clave) {
        return fila.get(clave) == null ? BigDecimal.ZERO : (BigDecimal) fila.get(clave);
    }

    /** Clase del movimiento segun su motivo (lo que escriben compras, produccion y traslados) o ajuste manual. */
    static String tipoDe(String motivo) {

        String texto = motivo == null ? "" : motivo.toLowerCase(Locale.ROOT);
        if (texto.startsWith("produccion #")) {
            return "Producción";
        }
        if (texto.startsWith("compra #")) {
            return "Compra";
        }
        if (texto.startsWith("traslado ")) {
            return "Traslado";
        }
        if (texto.contains("merma")) {
            return "Merma";
        }
        return "Ajuste";
    }

    /** Documento y motivo tal como se guardaron, separados por " · ". */
    static String origenDe(String documento, String motivo) {

        String texto = Stream.of(documento, motivo)
                .filter(t -> t != null && !t.isBlank())
                .map(String::trim)
                .reduce((a, b) -> a + " · " + b)
                .orElse("");
        return texto.isEmpty() ? "Sin documento ni motivo" : texto;
    }
}
