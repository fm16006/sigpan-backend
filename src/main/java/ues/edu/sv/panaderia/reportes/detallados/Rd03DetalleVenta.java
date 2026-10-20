package ues.edu.sv.panaderia.reportes.detallados;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.reportes.FormateadorValores;
import ues.edu.sv.panaderia.reportes.Reporte;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametroReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * RD-03 Detalle de venta con descuentos aplicados: reconstruye línea por línea el cálculo del total de una venta
 * de mostrador o de un pedido en línea (ambos son una fila de {@code ventas}; el número es el mismo).
 *
 * <p><b>Forma del resultado.</b> La tabla genérica del motor no tiene un lugar para "encabezado + detalle", y una
 * plantilla propia solo cambiaría el PDF (la pantalla y la hoja de cálculo seguirían sin encabezado). Por eso el
 * encabezado va como filas de sección al comienzo de la misma tabla (una línea de texto por dato en la primera
 * columna), seguido de la fila de títulos del detalle ("Producto", "Cant.", ...) y de las líneas. Así las tres
 * salidas (pantalla, PDF y XLSX) traen exactamente lo mismo, sin tocar el motor.</p>
 *
 * <p>Todo sale de lo que la venta guardó (DD-09): precio unitario, descuento, regla aplicada y desglose de IVA. Las
 * ventas anuladas o canceladas se muestran, marcadas, porque conservan su fila (DD-01); los pedidos en línea
 * sin entregar se muestran como reserva. El texto de la regla se traduce con el nombre actual de la promoción,
 * el combo o el tramo de mayoreo.</p>
 */
@Component
@RequiredArgsConstructor
public class Rd03DetalleVenta implements Reporte {

    public static final String CODIGO = "RD-03";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("concepto", "Producto / dato de la venta", TipoColumna.TEXTO, 14),
            ColumnaReporte.de("cantidad", "Cantidad", TipoColumna.ENTERO, 3),
            ColumnaReporte.de("precio", "Precio unitario", TipoColumna.MONEDA, 3),
            ColumnaReporte.de("subtotal", "Subtotal", TipoColumna.MONEDA, 3),
            ColumnaReporte.de("descuento", "Descuento", TipoColumna.MONEDA, 4),
            ColumnaReporte.de("regla", "Regla aplicada", TipoColumna.TEXTO, 7),
            ColumnaReporte.de("iva", "IVA", TipoColumna.TEXTO, 3),
            ColumnaReporte.de("totalLinea", "Total de línea", TipoColumna.MONEDA, 3));

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {
        return new DefinicionReporte(
                CODIGO,
                "Detalle de venta con descuentos aplicados",
                "detalle-venta",
                CategoriaReporte.DETALLADO,
                "Reconstruir línea por línea el cálculo del total, incluida la regla de descuento que se aplicó y por qué.",
                List.of(ParametroReporte.entero("numero", "Número de venta o pedido", true, null, 1, null)
                        .conAyuda("El número de la venta de mostrador o del pedido en línea (es el mismo número en ambos casos).")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        int numero = parametros.entero("numero").orElseThrow();
        Map<String, Object> venta = cabecera(numero);
        List<Map<String, Object>> lineas = lineas(numero);

        List<Map<String, Object>> filas = new ArrayList<>();
        agregarEncabezado(filas, venta, lineas);

        filas.add(texto("Detalle de la venta (precio y descuento tal como se guardaron)"));
        BigDecimal cantidad = BigDecimal.ZERO;
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> linea : lineas) {
            BigDecimal importe = ((BigDecimal) linea.get("subtotal"));
            BigDecimal descuentoLinea = (BigDecimal) linea.get("descuento");
            BigDecimal neto = importe.subtract(descuentoLinea);
            int unidades = (Integer) linea.get("cantidad");
            cantidad = cantidad.add(BigDecimal.valueOf(unidades));
            subtotal = subtotal.add(importe);
            descuento = descuento.add(descuentoLinea);
            total = total.add(neto);
            filas.add(fila(nombreLinea(linea), (long) unidades, (BigDecimal) linea.get("precio"), importe,
                    descuentoLinea, textoRegla((String) linea.get("regla")),
                    Boolean.TRUE.equals(linea.get("exento")) ? "Exento" : "Gravado", neto));
        }
        Map<String, Object> totales = fila("Totales de las líneas", cantidad.longValue(), null, subtotal, descuento,
                null, null, total);
        totales.values().removeIf(java.util.Objects::isNull);
        return new DatosReporte(filas, totales);
    }

    // ------------------------------------------------------------------ encabezado

    private void agregarEncabezado(List<Map<String, Object>> filas, Map<String, Object> v,
                                   List<Map<String, Object>> lineas) {

        String tipo = (String) v.get("tipo");
        String estado = (String) v.get("estado");
        boolean mostrador = ConsultasVentasBase.TIPO_MOSTRADOR.equals(tipo);
        int id = (Integer) v.get("id");

        filas.add(texto("Venta #" + id + " · " + (mostrador ? "Venta de mostrador" : "Pedido en línea")));
        filas.add(texto("Estado: " + estado + notaDeEstado(tipo, estado)));
        filas.add(texto("Fecha: " + ((Timestamp) v.get("fecha")).toLocalDateTime()
                .format(FormateadorValores.FECHA_HORA_SEGUNDOS)));
        String persona = (String) v.get("usuario");
        filas.add(texto((mostrador ? "Cajero: " : "Cliente: ") + (persona == null ? "—" : persona)));
        filas.add(texto("Sucursal: " + v.get("sucursal")
                + (mostrador && v.get("caja") != null ? " · Caja: " + v.get("caja") : "")));

        boolean aplicaIva = (Boolean) v.get("aplica_iva");
        boolean ivaIncluido = (Boolean) v.get("iva_incluido");
        BigDecimal tasa = (BigDecimal) v.get("tasa_iva_aplicada");
        filas.add(texto("IVA guardado en la venta: "
                + (aplicaIva ? "tasa " + FormateadorValores.formatear(TipoColumna.PORCENTAJE, tasa)
                + (ivaIncluido ? ", incluido en el precio" : ", sumado al precio") : "la venta no aplicó IVA")));
        filas.add(texto("Ventas gravadas: " + dinero(v.get("ventas_gravadas"))
                + " · Ventas exentas: " + dinero(v.get("ventas_exentas"))
                + " · IVA: " + dinero(v.get("iva"))));
        filas.add(texto("Subtotal: " + dinero(v.get("subtotal")) + " · Descuento: " + dinero(v.get("descuento"))
                + " · Total guardado: " + dinero(v.get("total"))));

        filas.add(texto(verificacion(v, lineas, aplicaIva, ivaIncluido)));

        // Por que cada regla: configuracion vigente de cada promocion, combo o tramo usados en las lineas.
        Set<String> reglas = new LinkedHashSet<>();
        for (Map<String, Object> linea : lineas) {
            if (linea.get("regla") != null) {
                reglas.add((String) linea.get("regla"));
            }
        }
        if (!reglas.isEmpty()) {
            filas.add(texto("Regla de descuento: de todas las reglas aplicables se aplica la que deja el menor "
                    + "total a pagar; ante un empate gana la de mayor prioridad y luego la más antigua (DD-04)."));
            for (String regla : reglas) {
                filas.add(texto("  " + textoRegla(regla) + " → " + explicacionRegla(regla)));
            }
        }
    }

    private static String notaDeEstado(String tipo, String estado) {
        if (ConsultasVentasBase.ESTADOS_ANULADOS.contains(estado)) {
            return " (marcada: conserva su fila por auditoría, DD-01, y no cuenta en las cifras de venta)";
        }
        if (ConsultasVentasBase.TIPO_EN_LINEA.equals(tipo) && !ConsultasVentasBase.ESTADO_ENTREGADO.equals(estado)) {
            return " (pedido sin entregar: es una reserva y todavía no cuenta como venta, DD-07)";
        }
        return "";
    }

    /** Reconstruye el total con las lineas y lo compara con lo guardado en la venta. */
    private static String verificacion(Map<String, Object> v, List<Map<String, Object>> lineas,
                                       boolean aplicaIva, boolean ivaIncluido) {

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        for (Map<String, Object> linea : lineas) {
            subtotal = subtotal.add((BigDecimal) linea.get("subtotal"));
            descuento = descuento.add((BigDecimal) linea.get("descuento"));
        }
        BigDecimal netoLineas = subtotal.subtract(descuento);
        BigDecimal iva = (BigDecimal) v.get("iva");
        boolean ivaSeSuma = aplicaIva && !ivaIncluido;
        BigDecimal totalCalculado = ivaSeSuma ? netoLineas.add(iva) : netoLineas;
        BigDecimal totalGuardado = (BigDecimal) v.get("total");

        boolean cuadra = subtotal.compareTo((BigDecimal) v.get("subtotal")) == 0
                && descuento.compareTo((BigDecimal) v.get("descuento")) == 0
                && totalCalculado.compareTo(totalGuardado) == 0
                && ((BigDecimal) v.get("ventas_gravadas")).add((BigDecimal) v.get("ventas_exentas")).add(iva)
                .compareTo(totalGuardado) == 0;

        return "Verificación: líneas " + dinero(subtotal) + " − descuento " + dinero(descuento)
                + " = " + dinero(netoLineas)
                + (ivaSeSuma ? " + IVA " + dinero(iva) + " = " + dinero(totalCalculado) : "")
                + " → " + (cuadra ? "cuadra con el total guardado (" + dinero(totalGuardado) + ")"
                : "NO cuadra: la venta guardó " + dinero(totalGuardado));
    }

    // ------------------------------------------------------------------ reglas

    /** "Promoción «X» (#2)", "Combo «Y» (#3)", "Mayoreo desde 12 u (#9)"; si la regla ya no existe, se dice. */
    String textoRegla(String regla) {

        if (regla == null || regla.isBlank()) {
            return null;
        }
        String[] partes = regla.split(":", 2);
        Integer id = partes.length == 2 ? entero(partes[1]) : null;
        if (id == null) {
            return regla;
        }
        return switch (partes[0]) {
            case "PROMOCION" -> nombreDe("SELECT nombre FROM promociones WHERE id = :id", id)
                    .map(n -> "Promoción «" + n + "» (#" + id + ")").orElse("Promoción #" + id + " (ya no existe)");
            case "COMBO" -> nombreDe("SELECT nombre FROM combos WHERE id = :id", id)
                    .map(n -> "Combo «" + n + "» (#" + id + ")").orElse("Combo #" + id + " (ya no existe)");
            case "ESCALA" -> nombreDe("SELECT CAST(cantidad_minima AS VARCHAR) FROM escala_precio WHERE id = :id", id)
                    .map(n -> "Mayoreo desde " + n + " u (#" + id + ")").orElse("Mayoreo #" + id + " (ya no existe)");
            default -> regla;
        };
    }

    private String explicacionRegla(String regla) {

        String[] partes = regla.split(":", 2);
        Integer id = partes.length == 2 ? entero(partes[1]) : null;
        if (id == null) {
            return "regla guardada en la línea";
        }
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        try {
            return switch (partes[0]) {
                case "PROMOCION" -> jdbc.queryForObject("""
                        SELECT tipo, valor, fecha_inicio, fecha_fin, prioridad, alcance FROM promociones WHERE id = :id
                        """, p, (rs, n) -> {
                    String valor = "PORCENTAJE".equals(rs.getString("tipo"))
                            ? FormateadorValores.formatear(TipoColumna.PORCENTAJE, rs.getBigDecimal("valor")) + " sobre el importe de la línea"
                            : dinero(rs.getBigDecimal("valor")) + " por unidad";
                    return valor + ", vigente del " + rs.getDate("fecha_inicio").toLocalDate().format(FormateadorValores.FECHA)
                            + " al " + rs.getDate("fecha_fin").toLocalDate().format(FormateadorValores.FECHA)
                            + ", prioridad " + rs.getInt("prioridad") + ", alcance " + rs.getString("alcance")
                            + " (configuración actual)";
                });
                case "COMBO" -> jdbc.queryForObject("SELECT precio FROM combos WHERE id = :id", p,
                        (rs, n) -> "precio conjunto " + dinero(rs.getBigDecimal("precio"))
                                + " por combo; el ahorro se reparte entre sus productos (configuración actual)");
                case "ESCALA" -> jdbc.queryForObject("SELECT cantidad_minima, precio_unitario FROM escala_precio WHERE id = :id", p,
                        (rs, n) -> "desde " + rs.getInt("cantidad_minima") + " u cada unidad cuesta "
                                + dinero(rs.getBigDecimal("precio_unitario")) + " (configuración actual)");
                default -> "regla guardada en la línea";
            };
        } catch (org.springframework.dao.EmptyResultDataAccessException e) {
            return "la regla ya no existe; el descuento se conserva como se guardó";
        }
    }

    private java.util.Optional<String> nombreDe(String sql, int id) {
        List<String> nombres = jdbc.query(sql, new MapSqlParameterSource("id", id), (rs, n) -> rs.getString(1));
        return nombres.stream().findFirst();
    }

    private static Integer entero(String texto) {
        try {
            return Integer.valueOf(texto.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ consultas

    private Map<String, Object> cabecera(int numero) {

        List<Map<String, Object>> ventas = jdbc.query("""
                SELECT v.id, v.tipo, v.estado, v.fecha, v.subtotal, v.descuento, v.total, v.aplica_iva, v.iva_incluido,
                       v.tasa_iva_aplicada, v.ventas_gravadas, v.ventas_exentas, v.iva,
                       u.nombre AS usuario, s.nombre AS sucursal,
                       CASE WHEN c.id IS NULL THEN NULL ELSE c.nombre || ' (' || c.codigo || ')' END AS caja
                FROM ventas v
                JOIN sucursales s ON s.id = v.sucursal_id
                LEFT JOIN usuarios u ON u.id = v.usuario_id
                LEFT JOIN cajas c ON c.id = v.caja_id
                WHERE v.id = :id
                """, new MapSqlParameterSource("id", numero), (rs, n) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            for (String columna : List.of("id", "tipo", "estado", "fecha", "subtotal", "descuento", "total",
                    "aplica_iva", "iva_incluido", "tasa_iva_aplicada", "ventas_gravadas", "ventas_exentas", "iva",
                    "usuario", "sucursal", "caja")) {
                m.put(columna, rs.getObject(columna));
            }
            return m;
        });
        if (ventas.isEmpty()) {
            throw new RecursoNoEncontradoException("La venta o pedido " + numero + " no existe.");
        }
        return ventas.get(0);
    }

    private List<Map<String, Object>> lineas(int numero) {

        return jdbc.query("""
                SELECT d.id, p.nombre, p.codigo, d.cantidad, d.precio, d.descuento, d.subtotal, d.exento, d.regla_aplicada
                FROM venta_detalle d
                JOIN productos p ON p.id = d.producto_id
                WHERE d.venta_id = :id
                ORDER BY d.id
                """, new MapSqlParameterSource("id", numero), (rs, n) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("nombre", rs.getString("nombre"));
            m.put("codigo", rs.getString("codigo"));
            m.put("cantidad", rs.getInt("cantidad"));
            m.put("precio", rs.getBigDecimal("precio"));
            m.put("descuento", rs.getBigDecimal("descuento"));
            m.put("subtotal", rs.getBigDecimal("subtotal"));
            m.put("exento", rs.getBoolean("exento"));
            m.put("regla", rs.getString("regla_aplicada"));
            return m;
        });
    }

    // ------------------------------------------------------------------ filas

    private static String nombreLinea(Map<String, Object> linea) {
        return linea.get("nombre") + " [" + linea.get("codigo") + "]";
    }

    private static String dinero(Object monto) {
        return FormateadorValores.formatear(TipoColumna.MONEDA, monto);
    }

    private static Map<String, Object> texto(String concepto) {
        return fila(concepto, null, null, null, null, null, null, null);
    }

    private static Map<String, Object> fila(String concepto, Long cantidad, BigDecimal precio, BigDecimal subtotal,
                                            BigDecimal descuento, String regla, String iva, BigDecimal totalLinea) {
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("concepto", concepto);
        fila.put("cantidad", cantidad);
        fila.put("precio", precio);
        fila.put("subtotal", subtotal);
        fila.put("descuento", descuento);
        fila.put("regla", regla);
        fila.put("iva", iva);
        fila.put("totalLinea", totalLinea);
        return fila;
    }
}
