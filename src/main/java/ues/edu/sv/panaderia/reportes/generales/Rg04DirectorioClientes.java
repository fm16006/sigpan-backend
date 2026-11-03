package ues.edu.sv.panaderia.reportes.generales;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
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
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RG-04 Directorio general de clientes registrados: dimensiona la base de clientes del canal en linea.
 *
 * <p>Cliente es toda cuenta con el rol CLIENTE. Estado de la cuenta (el modelo de {@code usuarios}):
 * INACTIVA = {@code activo = false} (sin confirmar el correo o desactivada); BLOQUEADA = activa pero con
 * {@code bloqueado_hasta} en el futuro (intentos fallidos de inicio de sesion); ACTIVA = el resto.
 * La fecha y el metodo de registro salen de la bitacora (evento CREAR_CUENTA registrado por la propia cuenta:
 * "con Google" o por correo y contrasena); si la cuenta no tiene ese registro (p. ej. la creo un administrador)
 * quedan en blanco / "Sin dato". Los pedidos y el monto son las ventas netas en linea de la capa base (solo
 * pedidos ENTREGADO, DD-07). Nunca se expone la contrasena ni otro dato de acceso.</p>
 */
@Component
@RequiredArgsConstructor
public class Rg04DirectorioClientes implements Reporte {

    public static final String CODIGO = "RG-04";

    public static final String ESTADO_ACTIVA = "ACTIVA";
    public static final String ESTADO_BLOQUEADA = "BLOQUEADA";
    public static final String ESTADO_INACTIVA = "INACTIVA";

    static final String METODO_GOOGLE = "Google";
    static final String METODO_CONTRASENA = "Correo y contraseña";
    static final String METODO_SIN_DATO = "Sin dato";

    /** Limites de "todos los tiempos" para la capa base de ventas (que siempre pide un periodo). */
    private static final LocalDate DESDE_SIEMPRE = LocalDate.of(2000, 1, 1);
    private static final LocalDate HASTA_SIEMPRE = LocalDate.of(2999, 12, 31);

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("nombre", "Nombre", TipoColumna.TEXTO, 118),
            ColumnaReporte.de("correo", "Correo", TipoColumna.TEXTO, 150),
            ColumnaReporte.de("telefono", "Teléfono", TipoColumna.TEXTO, 60),
            ColumnaReporte.de("fechaRegistro", "Fecha de registro", TipoColumna.FECHA, 62),
            ColumnaReporte.de("estado", "Estado", TipoColumna.TEXTO, 56),
            ColumnaReporte.de("metodoRegistro", "Método de registro", TipoColumna.TEXTO, 100),
            ColumnaReporte.de("pedidosEntregados", "Pedidos entregados", TipoColumna.ENTERO, 52),
            ColumnaReporte.de("montoComprado", "Monto comprado", TipoColumna.MONEDA, 60),
            ColumnaReporte.de("ultimoPedido", "Último pedido", TipoColumna.FECHA, 62));

    private final NamedParameterJdbcTemplate jdbc;
    private final ConsultasVentasBase base;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        return new DefinicionReporte(
                CODIGO,
                "Directorio general de clientes registrados",
                "directorio-clientes",
                CategoriaReporte.GENERAL,
                "Dimensionar la base de clientes del canal en línea y planificar acciones comerciales.",
                List.of(ParametroReporte.lista("estado", "Estado de la cuenta", false, null, List.of(
                                new OpcionParametro(ESTADO_ACTIVA, "Activa"),
                                new OpcionParametro(ESTADO_BLOQUEADA, "Bloqueada"),
                                new OpcionParametro(ESTADO_INACTIVA, "Inactiva")))
                        .sinFiltro("Todas")
                        .conAyuda("Inactiva: correo sin confirmar o cuenta desactivada. Bloqueada: demasiados "
                                + "intentos fallidos de inicio de sesión.")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.AUDITOR),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        // Mismo "venta neta en linea" que el resto de los reportes: pedidos ENTREGADO (DD-07).
        ConsultaBase pedidos = base.ventasNetas(new FiltroVentas(DESDE_SIEMPRE, HASTA_SIEMPRE,
                ConsultasVentasBase.TIPO_EN_LINEA));
        pedidos.parametros().addValue("ahora", OffsetDateTime.now(reloj));

        String estado = parametros.texto("estado").orElse(null);
        String filtroEstado = estado == null ? "" : switch (estado) {
            case ESTADO_INACTIVA -> " AND NOT u.activo\n";
            case ESTADO_BLOQUEADA -> " AND u.activo AND u.bloqueado_hasta > :ahora\n";
            default -> " AND u.activo AND (u.bloqueado_hasta IS NULL OR u.bloqueado_hasta <= :ahora)\n";
        };

        List<Map<String, Object>> filas = jdbc.query("""
                SELECT u.nombre, u.email, u.telefono,
                       CASE WHEN NOT u.activo THEN 'INACTIVA'
                            WHEN u.bloqueado_hasta > :ahora THEN 'BLOQUEADA'
                            ELSE 'ACTIVA' END                    AS estado,
                       alta.fecha                                AS registrado,
                       alta.mensaje                              AS mensaje_alta,
                       ped.entregados, ped.monto, ped.ultimo
                FROM usuarios u
                JOIN roles r ON r.id = u.rol_id AND r.nombre = 'CLIENTE'
                LEFT JOIN LATERAL (
                    SELECT l.fecha, l.mensaje
                    FROM logs l
                    JOIN eventos e ON e.id = l.evento_id AND e.titulo = 'CREAR_CUENTA'
                    WHERE l.usuario_id = u.id
                    ORDER BY l.fecha, l.id
                    LIMIT 1) alta ON TRUE
                CROSS JOIN LATERAL (
                    SELECT COUNT(*) AS entregados, COALESCE(SUM(v.total), 0) AS monto, MAX(v.fecha) AS ultimo
                """ + pedidos.desdeDondeSql() + """
                      AND v.usuario_id = u.id) ped
                WHERE TRUE
                """ + filtroEstado + """
                ORDER BY u.nombre, u.id
                """, pedidos.parametros(),
                (rs, n) -> {
                    Timestamp registrado = rs.getTimestamp("registrado");
                    Timestamp ultimo = rs.getTimestamp("ultimo");
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("nombre", rs.getString("nombre"));
                    fila.put("correo", rs.getString("email"));
                    fila.put("telefono", rs.getString("telefono"));
                    fila.put("fechaRegistro", registrado == null ? null : registrado.toLocalDateTime().toLocalDate());
                    fila.put("estado", etiquetaEstado(rs.getString("estado")));
                    fila.put("metodoRegistro", metodo(rs.getString("mensaje_alta")));
                    fila.put("pedidosEntregados", rs.getLong("entregados"));
                    fila.put("montoComprado", rs.getBigDecimal("monto"));
                    fila.put("ultimoPedido", ultimo == null ? null : ultimo.toLocalDateTime().toLocalDate());
                    return fila;
                });

        long pedidosTotal = 0;
        BigDecimal monto = BigDecimal.ZERO;
        for (Map<String, Object> f : filas) {
            pedidosTotal += (Long) f.get("pedidosEntregados");
            monto = monto.add((BigDecimal) f.get("montoComprado"));
        }
        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("nombre", "Totales: " + filas.size() + (filas.size() == 1 ? " cliente" : " clientes"));
        totales.put("pedidosEntregados", pedidosTotal);
        totales.put("montoComprado", monto);
        return new DatosReporte(filas, totales);
    }

    static String etiquetaEstado(String estado) {
        return switch (estado) {
            case ESTADO_INACTIVA -> "Inactiva";
            case ESTADO_BLOQUEADA -> "Bloqueada";
            default -> "Activa";
        };
    }

    /** El metodo con que la cuenta se registro, segun el mensaje que dejo la bitacora. */
    static String metodo(String mensajeAlta) {
        if (mensajeAlta == null) {
            return METODO_SIN_DATO;
        }
        if (mensajeAlta.contains("Google")) {
            return METODO_GOOGLE;
        }
        return mensajeAlta.startsWith("Registro de cliente") ? METODO_CONTRASENA : METODO_SIN_DATO;
    }
}
