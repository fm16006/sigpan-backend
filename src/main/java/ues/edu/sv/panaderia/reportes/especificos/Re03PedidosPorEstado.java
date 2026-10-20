package ues.edu.sv.panaderia.reportes.especificos;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.reportes.FormateadorValores;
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
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RE-03 Pedidos en linea por estado: localizar los pedidos estancados y medir el tiempo de ciclo de atencion.
 *
 * <p>Es un reporte de pedidos, no de ventas: lista todos los pedidos en linea hechos en el periodo (fecha del
 * pedido), tambien los cancelados y los que siguen en curso, que la capa base de ventas deja fuera por ser
 * reserva (DD-07). Los tiempos salen del historial {@code pedido_estado}:</p>
 * <ul>
 *   <li><b>Horas en el estado actual</b>: desde que el pedido entro a su estado actual hasta ahora (reloj del
 *       negocio). Solo para los pedidos en curso (PENDIENTE, EN_PREPARACION, LISTO); en ENTREGADO y CANCELADO el
 *       estado ya no cambia y la celda queda vacia.</li>
 *   <li><b>Horas de ciclo</b>: desde que se hizo el pedido hasta que el historial lo marca ENTREGADO. Vacio si
 *       el pedido no se entrego.</li>
 * </ul>
 * <p>Orden: primero los pedidos en curso, del mas estancado al menos; luego entregados y cancelados, del mas
 * reciente al mas antiguo. En la fila de totales: cantidad de pedidos por estado, el ciclo promedio de los
 * entregados y la suma de los totales sin contar los cancelados.</p>
 */
@Component
@RequiredArgsConstructor
public class Re03PedidosPorEstado implements Reporte {

    public static final String CODIGO = "RE-03";

    /** Estados reales de un pedido en linea, en el orden de su ciclo. */
    static final List<String> ESTADOS = List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO", "CANCELADO");
    private static final List<String> EN_CURSO = List.of("PENDIENTE", "EN_PREPARACION", "LISTO");

    private static final BigDecimal MINUTOS_POR_HORA = BigDecimal.valueOf(60);

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            // Pesos en puntos sobre 540 de ancho util (carta vertical): ninguna palabra ni cifra se parte.
            ColumnaReporte.de("pedido", "Pedido", TipoColumna.TEXTO, 44),
            ColumnaReporte.de("cliente", "Cliente", TipoColumna.TEXTO, 84),
            ColumnaReporte.de("fecha", "Fecha del pedido", TipoColumna.TEXTO, 92),
            ColumnaReporte.de("estado", "Estado actual", TipoColumna.TEXTO, 106),
            ColumnaReporte.de("horasEnEstado", "Horas en estado", TipoColumna.DECIMAL, 74),
            ColumnaReporte.de("horasCiclo", "Horas de ciclo", TipoColumna.DECIMAL, 74),
            ColumnaReporte.de("total", "Total", TipoColumna.MONEDA, 66));

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);
        List<OpcionParametro> estados = ESTADOS.stream()
                .map(e -> new OpcionParametro(e, etiqueta(e)))
                .toList();

        return new DefinicionReporte(
                CODIGO,
                "Pedidos en línea por estado",
                "pedidos-por-estado",
                CategoriaReporte.ESPECIFICO,
                "Localizar los pedidos estancados y medir el tiempo de ciclo de atención. Lista todos los pedidos "
                        + "en línea del período (también cancelados y en curso). Los tiempos salen del historial de "
                        + "estados: las horas en el estado actual solo se calculan para pedidos en curso, y las "
                        + "horas de ciclo van desde el pedido hasta su entrega. En los totales: cantidad por estado, "
                        + "ciclo promedio y suma de totales sin cancelados.",
                List.of(
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).toString(), hoy.toString()),
                        ParametroReporte.lista("estado", "Estado", false, null, estados)),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.DESPACHADOR),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        MapSqlParameterSource sql = new MapSqlParameterSource()
                .addValue("desde", parametros.fechaObligatoria("desde").atStartOfDay())
                .addValue("hastaExclusivo", parametros.fechaObligatoria("hasta").plusDays(1).atStartOfDay())
                .addValue("estado", parametros.texto("estado").orElse(null));
        LocalDateTime ahora = LocalDateTime.now(reloj);

        List<Pedido> pedidos = jdbc.query("""
                SELECT v.id, v.fecha, v.estado, v.total,
                       u.nombre AS cliente,
                       COALESCE((SELECT MAX(pe.fecha) FROM pedido_estado pe
                                 WHERE pe.venta_id = v.id AND pe.estado = v.estado), v.fecha) AS desde_estado,
                       (SELECT MIN(pe.fecha) FROM pedido_estado pe
                        WHERE pe.venta_id = v.id AND pe.estado = 'ENTREGADO') AS entregado_en
                FROM ventas v
                LEFT JOIN usuarios u ON u.id = v.usuario_id
                WHERE v.tipo = 'EN_LINEA'
                  AND v.fecha >= :desde
                  AND v.fecha < :hastaExclusivo
                  AND (CAST(:estado AS VARCHAR) IS NULL OR v.estado = CAST(:estado AS VARCHAR))
                """,
                sql,
                (rs, n) -> {
                    Timestamp entregado = rs.getTimestamp("entregado_en");
                    LocalDateTime fecha = rs.getTimestamp("fecha").toLocalDateTime();
                    String estado = rs.getString("estado");
                    LocalDateTime desdeEstado = rs.getTimestamp("desde_estado").toLocalDateTime();
                    return new Pedido(
                            rs.getInt("id"),
                            rs.getString("cliente"),
                            fecha,
                            estado,
                            EN_CURSO.contains(estado) ? horas(desdeEstado, ahora) : null,
                            "ENTREGADO".equals(estado) && entregado != null
                                    ? horas(fecha, entregado.toLocalDateTime()) : null,
                            rs.getBigDecimal("total"));
                });

        List<Pedido> ordenados = new ArrayList<>(pedidos);
        ordenados.sort((a, b) -> {
            boolean aCurso = a.horasEnEstado() != null;
            boolean bCurso = b.horasEnEstado() != null;
            if (aCurso != bCurso) {
                return aCurso ? -1 : 1;
            }
            if (aCurso) {
                int porHoras = b.horasEnEstado().compareTo(a.horasEnEstado());
                return porHoras != 0 ? porHoras : Integer.compare(a.id(), b.id());
            }
            int porFecha = b.fecha().compareTo(a.fecha());
            return porFecha != 0 ? porFecha : Integer.compare(b.id(), a.id());
        });

        Map<String, Long> porEstado = new LinkedHashMap<>();
        ESTADOS.forEach(e -> porEstado.put(e, 0L));
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal sumaCiclo = BigDecimal.ZERO;
        long entregadosConCiclo = 0;

        List<Map<String, Object>> filas = new ArrayList<>();
        for (Pedido p : ordenados) {
            porEstado.merge(p.estado(), 1L, Long::sum);
            if (!"CANCELADO".equals(p.estado())) {
                total = total.add(p.total());
            }
            if (p.horasCiclo() != null) {
                sumaCiclo = sumaCiclo.add(p.horasCiclo());
                entregadosConCiclo++;
            }

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("pedido", "#" + p.id());
            fila.put("cliente", p.cliente() == null ? "Sin cuenta" : p.cliente());
            fila.put("fecha", p.fecha().format(FormateadorValores.FECHA_HORA));
            fila.put("estado", etiqueta(p.estado()));
            fila.put("horasEnEstado", p.horasEnEstado());
            fila.put("horasCiclo", p.horasCiclo());
            fila.put("total", p.total());
            filas.add(fila);
        }

        List<String> resumen = new ArrayList<>();
        // Espacio duro entre el estado y su cantidad: el PDF solo parte el resumen entre estado y estado.
        porEstado.forEach((estado, cantidad) -> resumen.add((etiqueta(estado) + " " + cantidad).replace(' ', '\u00A0')));

        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("pedido", "Totales");
        totales.put("cliente", pedidos.size() + (pedidos.size() == 1 ? " pedido" : " pedidos"));
        totales.put("estado", String.join(" · ", resumen));
        totales.put("horasCiclo", entregadosConCiclo == 0 ? null
                : sumaCiclo.divide(BigDecimal.valueOf(entregadosConCiclo), 2, RoundingMode.HALF_UP));
        totales.put("total", total);
        return new DatosReporte(filas, Filas.sinNulos(totales));
    }

    /** Horas entre dos instantes con dos decimales; nunca negativas (el reloj del negocio puede ir un poco atras). */
    private static BigDecimal horas(LocalDateTime desde, LocalDateTime hasta) {
        long segundos = Math.max(0, Duration.between(desde, hasta).getSeconds());
        return BigDecimal.valueOf(segundos).divide(MINUTOS_POR_HORA.multiply(MINUTOS_POR_HORA), 2, RoundingMode.HALF_UP);
    }

    static String etiqueta(String estado) {
        return switch (estado) {
            case "PENDIENTE" -> "Pendiente";
            case "EN_PREPARACION" -> "En preparación";
            case "LISTO" -> "Listo";
            case "ENTREGADO" -> "Entregado";
            case "CANCELADO" -> "Cancelado";
            default -> estado;
        };
    }

    private record Pedido(int id, String cliente, LocalDateTime fecha, String estado, BigDecimal horasEnEstado,
                          BigDecimal horasCiclo, BigDecimal total) {
    }
}
