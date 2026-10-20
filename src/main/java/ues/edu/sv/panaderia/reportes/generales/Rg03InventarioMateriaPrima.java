package ues.edu.sv.panaderia.reportes.generales;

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
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RG-03 Inventario general de materia prima valorizado: capital inmovilizado en bodega e insumos sin movimiento.
 *
 * <p>La existencia a la fecha de corte se reconstruye con el kardex: la existencia actual menos lo que entro y
 * salio despues del corte (con corte igual a hoy coincide con la existencia actual). El costo unitario es el
 * costo promedio ponderado que dejo el ultimo movimiento hasta el corte en cada sucursal; el valor es existencia
 * por costo, sumado por insumo y redondeado a centavos. Un insumo esta "sin movimiento" cuando tiene existencia y
 * su ultimo movimiento hasta el corte es de hace mas de N dias (o nunca tuvo uno).</p>
 */
@Component
@RequiredArgsConstructor
public class Rg03InventarioMateriaPrima implements Reporte {

    public static final String CODIGO = "RG-03";
    public static final int DIAS_SIN_MOVIMIENTO_POR_DEFECTO = 30;

    static final String ESTADO_NORMAL = "Normal";
    static final String ESTADO_BAJO_MINIMO = "Bajo el mínimo";
    static final String ESTADO_SIN_MOVIMIENTO = "Sin movimiento";
    static final String ESTADO_AMBOS = "Bajo el mínimo y sin movimiento";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("insumo", "Insumo", TipoColumna.TEXTO, 5),
            ColumnaReporte.de("unidad", "Unidad", TipoColumna.TEXTO, 2),
            ColumnaReporte.de("existencia", "Existencia", TipoColumna.CANTIDAD),
            ColumnaReporte.de("stockMinimo", "Mínimo", TipoColumna.CANTIDAD),
            ColumnaReporte.de("costoUnitario", "Costo unitario", TipoColumna.COSTO),
            ColumnaReporte.de("valor", "Valor", TipoColumna.MONEDA),
            ColumnaReporte.de("ultimoMovimiento", "Último movimiento", TipoColumna.FECHA, 3),
            ColumnaReporte.de("diasSinMovimiento", "Días sin movimiento", TipoColumna.ENTERO, 3),
            ColumnaReporte.de("estado", "Estado", TipoColumna.TEXTO, 4));

    private final NamedParameterJdbcTemplate jdbc;
    private final SucursalRepository sucursalRepository;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        List<OpcionParametro> sucursales = sucursalRepository.findAll().stream()
                .sorted(Comparator.comparing(Sucursal::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(s -> new OpcionParametro(String.valueOf(s.getId()), s.getNombre()))
                .toList();

        return new DefinicionReporte(
                CODIGO,
                "Inventario general de materia prima valorizado",
                "inventario-materia-prima",
                CategoriaReporte.GENERAL,
                "Conocer el capital inmovilizado en bodega y detectar insumos sin movimiento.",
                List.of(
                        ParametroReporte.fecha("corte", "Fecha de corte", true, LocalDate.now(reloj).toString())
                                .conAyuda("La existencia y el costo se reconstruyen desde el kardex hasta el final de ese día."),
                        ParametroReporte.lista("sucursalId", "Sucursal", false, null, sucursales).sinFiltro("Todas"),
                        ParametroReporte.entero("diasSinMovimiento", "Días para considerar sin movimiento", false,
                                String.valueOf(DIAS_SIN_MOVIMIENTO_POR_DEFECTO), 1, 3650)),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO),
                true,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate corte = parametros.fechaObligatoria("corte");
        int dias = parametros.entero("diasSinMovimiento").orElse(DIAS_SIN_MOVIMIENTO_POR_DEFECTO);
        Integer sucursalId = parametros.texto("sucursalId").map(Integer::valueOf).orElse(null);

        MapSqlParameterSource valores = new MapSqlParameterSource()
                .addValue("corteExclusivo", corte.plusDays(1).atStartOfDay());
        String filtroSucursal = "";
        if (sucursalId != null) {
            filtroSucursal = " AND i.sucursal_id = :sucursalId\n";
            valores.addValue("sucursalId", sucursalId);
        }

        // Una fila por inventario (insumo en una sucursal) con su existencia, costo y ultimo movimiento al corte;
        // despues se suma por insumo.
        List<Map<String, Object>> filas = jdbc.query("""
                WITH por_inventario AS (
                    SELECT i.materia_prima_id,
                           i.cantidad - COALESCE(SUM(CASE m.tipo WHEN 'ENTRADA' THEN m.cantidad ELSE -m.cantidad END)
                                                 FILTER (WHERE m.fecha >= :corteExclusivo), 0)  AS existencia,
                           MAX(m.fecha) FILTER (WHERE m.fecha < :corteExclusivo)                AS ultimo,
                           (SELECT u.costo_final FROM movimientos_inventario u
                            WHERE u.inventario_id = i.id AND u.fecha < :corteExclusivo
                            ORDER BY u.fecha DESC, u.id DESC LIMIT 1)                           AS costo
                    FROM inventario_materia_prima i
                    LEFT JOIN movimientos_inventario m ON m.inventario_id = i.id
                    WHERE TRUE
                """ + filtroSucursal + """
                    GROUP BY i.id
                )
                SELECT mp.nombre, mp.unidad_medida, mp.stock_minimo, mp.activo,
                       COALESCE(SUM(pi.existencia), 0)                              AS existencia,
                       COALESCE(SUM(pi.existencia * COALESCE(pi.costo, 0)), 0)      AS valor,
                       MAX(pi.ultimo)                                               AS ultimo
                FROM materias_primas mp
                LEFT JOIN por_inventario pi ON pi.materia_prima_id = mp.id
                GROUP BY mp.id
                ORDER BY mp.nombre, mp.id
                """, valores,
                (rs, n) -> {
                    Timestamp ultimo = rs.getTimestamp("ultimo");
                    return Fila.de(rs.getString("nombre"), rs.getString("unidad_medida"),
                            rs.getBigDecimal("existencia"), rs.getBigDecimal("stock_minimo"),
                            rs.getBigDecimal("valor"), ultimo == null ? null : ultimo.toLocalDateTime(),
                            rs.getBoolean("activo"));
                }).stream()
                .filter(f -> f.activo() || f.existencia().signum() != 0)
                .sorted(Comparator.comparing(Fila::valor).reversed().thenComparing(Fila::insumo))
                .map(f -> f.aMapa(corte, dias))
                .toList();

        BigDecimal valorTotal = filas.stream().map(f -> (BigDecimal) f.get("valor")).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("insumo", "Totales");
        totales.put("valor", valorTotal);
        return new DatosReporte(filas, totales);
    }

    private record Fila(String insumo, String unidad, BigDecimal existencia, BigDecimal stockMinimo, BigDecimal valor,
                        BigDecimal costoUnitario, LocalDateTime ultimo, boolean activo) {

        static Fila de(String insumo, String unidad, BigDecimal existencia, BigDecimal stockMinimo,
                       BigDecimal valorSinRedondear, LocalDateTime ultimo, boolean activo) {
            // Costo promedio ponderado de la existencia, calculado con el valor sin redondear;
            // si no hay existencia, no hay valor que repartir.
            BigDecimal costo = existencia.signum() > 0
                    ? valorSinRedondear.divide(existencia, 4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(4);
            return new Fila(insumo, unidad, existencia, stockMinimo,
                    valorSinRedondear.setScale(2, RoundingMode.HALF_UP), costo, ultimo, activo);
        }

        Map<String, Object> aMapa(LocalDate corte, int diasLimite) {

            Long dias = ultimo == null ? null : ChronoUnit.DAYS.between(ultimo.toLocalDate(), corte);
            boolean sinMovimiento = existencia.signum() > 0 && (dias == null || dias > diasLimite);
            boolean bajoMinimo = existencia.compareTo(stockMinimo) < 0;

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("insumo", insumo);
            fila.put("unidad", unidad);
            fila.put("existencia", existencia);
            fila.put("stockMinimo", stockMinimo);
            fila.put("costoUnitario", costoUnitario);
            fila.put("valor", valor);
            fila.put("ultimoMovimiento", ultimo == null ? null : ultimo.toLocalDate());
            fila.put("diasSinMovimiento", dias);
            fila.put("estado", sinMovimiento && bajoMinimo ? ESTADO_AMBOS
                    : sinMovimiento ? ESTADO_SIN_MOVIMIENTO
                    : bajoMinimo ? ESTADO_BAJO_MINIMO : ESTADO_NORMAL);
            return fila;
        }
    }
}
