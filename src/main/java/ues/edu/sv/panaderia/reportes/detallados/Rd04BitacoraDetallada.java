package ues.edu.sv.panaderia.reportes.detallados;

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

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RD-04 Bitácora detallada de auditoría: quién hizo qué operación, cuándo y con qué valor anterior y posterior.
 *
 * <p>Lee la misma tabla {@code logs} y usa el mismo rango, el mismo orden (lo más reciente primero) y el mismo texto
 * de los valores que la pantalla de bitácora, de modo que ambas cuadran registro por registro. Es el reporte
 * más sensible: solo el ADMINISTRADOR. La bitácora no guarda la entidad como dato estructurado: "Entidad" es el
 * mensaje que dejó la operación y el id es el del registro que se auditó (propiedad "id" del valor guardado).
 * El usuario sale con su nombre y su id (como la pantalla, que solo muestra el id) y con su rol de hoy.</p>
 *
 * <p>En el PDF los valores se recortan con "…" para que no desborden la página; la pantalla y la hoja de cálculo
 * traen el texto completo.</p>
 */
@Component
@RequiredArgsConstructor
public class Rd04BitacoraDetallada implements Reporte {

    public static final String CODIGO = "RD-04";

    /** Caracteres de cada valor que caben cómodamente en el PDF; el resto se ve en pantalla y en la hoja de cálculo. */
    static final int MAX_CARACTERES_PDF = 320;

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("fecha", "Fecha y hora", TipoColumna.FECHA_HORA, 8),
            ColumnaReporte.de("usuario", "Usuario", TipoColumna.TEXTO, 5),
            ColumnaReporte.de("rol", "Rol actual", TipoColumna.TEXTO, 7),
            ColumnaReporte.de("operacion", "Operación", TipoColumna.TEXTO, 11),
            ColumnaReporte.de("entidad", "Entidad / descripción", TipoColumna.TEXTO, 6),
            ColumnaReporte.de("registroId", "Id", TipoColumna.ENTERO, 2),
            ColumnaReporte.de("valorAnterior", "Valor anterior", TipoColumna.TEXTO, 8).recortadaEnPdf(MAX_CARACTERES_PDF),
            ColumnaReporte.de("valorPosterior", "Valor posterior", TipoColumna.TEXTO, 8).recortadaEnPdf(MAX_CARACTERES_PDF));

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);

        List<OpcionParametro> usuarios = jdbc.query("""
                SELECT u.id, u.nombre, r.nombre AS rol
                FROM usuarios u
                JOIN roles r ON r.id = u.rol_id
                WHERE EXISTS (SELECT 1 FROM logs l WHERE l.usuario_id = u.id)
                ORDER BY lower(u.nombre), u.id
                """, Map.of(), (rs, n) -> new OpcionParametro(String.valueOf(rs.getInt("id")),
                rs.getString("nombre") + " (" + rs.getString("rol") + ")"));

        List<OpcionParametro> operaciones = jdbc.query("""
                SELECT DISTINCT titulo FROM eventos ORDER BY titulo
                """, Map.of(), (rs, n) -> new OpcionParametro(rs.getString("titulo"), rs.getString("titulo")));

        return new DefinicionReporte(
                CODIGO,
                "Bitácora detallada de auditoría",
                "bitacora-auditoria",
                CategoriaReporte.DETALLADO,
                "Determinar quién realizó una operación sensible, cuándo y cuáles fueron los valores anterior y posterior.",
                List.of(
                        ParametroReporte.lista("usuarioId", "Usuario", false, null, usuarios),
                        ParametroReporte.lista("operacion", "Tipo de operación", false, null, operaciones),
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).toString(), hoy.toString())),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.AUDITOR),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate desde = parametros.fechaObligatoria("desde");
        LocalDate hasta = parametros.fechaObligatoria("hasta");

        MapSqlParameterSource sql = new MapSqlParameterSource()
                .addValue("desde", desde.atStartOfDay())
                .addValue("hastaExclusivo", hasta.plusDays(1).atStartOfDay())
                .addValue("usuarioId", parametros.texto("usuarioId").map(Integer::valueOf).orElse(null))
                .addValue("operacion", parametros.texto("operacion").orElse(null));

        List<Map<String, Object>> filas = jdbc.query("""
                SELECT l.fecha, u.id AS usuario_id, u.nombre AS usuario, r.nombre AS rol, e.titulo AS operacion,
                       l.mensaje, l.valor_anterior, l.valor
                FROM logs l
                JOIN eventos e ON e.id = l.evento_id
                JOIN usuarios u ON u.id = l.usuario_id
                JOIN roles r ON r.id = u.rol_id
                WHERE l.fecha >= :desde AND l.fecha < :hastaExclusivo
                  AND (CAST(:usuarioId AS INTEGER) IS NULL OR l.usuario_id = :usuarioId)
                  AND (CAST(:operacion AS VARCHAR) IS NULL OR e.titulo = :operacion)
                ORDER BY l.fecha DESC, l.id DESC
                """, sql, (rs, n) -> {
            String anterior = rs.getString("valor_anterior");
            String posterior = rs.getString("valor");

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("fecha", rs.getTimestamp("fecha").toLocalDateTime());
            fila.put("usuario", rs.getString("usuario") + " (#" + rs.getInt("usuario_id") + ")");
            fila.put("rol", rs.getString("rol"));
            fila.put("operacion", rs.getString("operacion"));
            fila.put("entidad", rs.getString("mensaje"));
            fila.put("registroId", TextoBitacora.idDelRegistro(posterior, anterior).orElse(null));
            fila.put("valorAnterior", TextoBitacora.formatear(anterior));
            fila.put("valorPosterior", TextoBitacora.formatear(posterior));
            return fila;
        });

        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("usuario", filas.size() + (filas.size() == 1 ? " registro" : " registros"));
        return new DatosReporte(filas, totales);
    }
}
