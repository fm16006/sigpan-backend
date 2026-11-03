package ues.edu.sv.panaderia.reportes.generales;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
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
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RG-02 Catalogo general de productos y precios vigentes: sirve para verificar que la lista de precios que se
 * publica en el punto de venta y en la tienda en linea es consistente.
 *
 * <p>El precio sale de la linea de tiempo {@code precios_producto_historial} (V26): es el ultimo periodo abierto
 * hasta el final de la fecha de corte, no el precio de hoy. Un producto creado despues de la fecha de corte no
 * aparece. El resto de los datos del producto (activo, canales, exento de IVA, categoria) son los actuales: el
 * sistema no guarda su historia. La existencia si se reconstruye a la fecha de corte desde el kardex.</p>
 */
@Component
@RequiredArgsConstructor
public class Rg02CatalogoPrecios implements Reporte {

    public static final String CODIGO = "RG-02";

    // Son 13 columnas en una hoja horizontal de 720 puntos: los pesos son casi puntos, para que ninguna palabra se parta.
    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("codigo", "Código", TipoColumna.TEXTO, 52),
            ColumnaReporte.de("producto", "Producto", TipoColumna.TEXTO, 100),
            ColumnaReporte.de("categoria", "Categoría", TipoColumna.TEXTO, 60),
            ColumnaReporte.de("especialidad", "Especialidad", TipoColumna.TEXTO, 64),
            ColumnaReporte.de("tipo", "Tipo", TipoColumna.TEXTO, 54),
            ColumnaReporte.de("precio", "Precio vigente", TipoColumna.MONEDA, 50),
            ColumnaReporte.de("vigenteDesde", "Vigente desde", TipoColumna.FECHA, 58),
            ColumnaReporte.de("disponiblePos", "Punto de venta", TipoColumna.TEXTO, 38),
            ColumnaReporte.de("disponibleTienda", "Tienda en línea", TipoColumna.TEXTO, 38),
            ColumnaReporte.de("exentoIva", "Exento de IVA", TipoColumna.TEXTO, 38),
            ColumnaReporte.de("activo", "Activo", TipoColumna.TEXTO, 32),
            ColumnaReporte.de("existencia", "Existencia", TipoColumna.DECIMAL, 50),
            ColumnaReporte.de("observaciones", "Observaciones", TipoColumna.TEXTO, 86));

    private final NamedParameterJdbcTemplate jdbc;
    private final CategoriaRepository categoriaRepository;
    private final Clock reloj;

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        List<OpcionParametro> categorias = categoriaRepository.findAllByOrderByNombreAsc().stream()
                .map((Categoria c) -> new OpcionParametro(String.valueOf(c.getId()), c.getNombre()))
                .toList();

        return new DefinicionReporte(
                CODIGO,
                "Catálogo general de productos y precios vigentes",
                "catalogo-precios",
                CategoriaReporte.GENERAL,
                "Verificar la consistencia de la lista de precios publicada en ambos canales.",
                List.of(
                        ParametroReporte.fecha("corte", "Fecha de corte", true, LocalDate.now(reloj).toString())
                                .conAyuda("El precio y la existencia son los de esa fecha. Estado, canales, exento de IVA "
                                        + "y categoría son los actuales."),
                        ParametroReporte.lista("categoriaId", "Categoría", false, null, categorias).sinFiltro("Todas"),
                        ParametroReporte.booleano("incluirInactivos", "Incluir productos inactivos", "false")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.AUDITOR),
                false,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate corte = parametros.fechaObligatoria("corte");
        MapSqlParameterSource valores = new MapSqlParameterSource()
                .addValue("corteExclusivo", corte.plusDays(1).atStartOfDay());

        StringBuilder filtros = new StringBuilder();
        if (!parametros.booleano("incluirInactivos")) {
            filtros.append(" AND p.activo\n");
        }
        if (parametros.texto("categoriaId").isPresent()) {
            filtros.append(" AND p.categoria_id = :categoriaId\n");
            valores.addValue("categoriaId", Integer.valueOf(parametros.texto("categoriaId").get()));
        }

        List<Map<String, Object>> filas = jdbc.query("""
                SELECT p.codigo, p.nombre, c.nombre AS categoria, p.especialidad, p.tipo,
                       h.precio,
                       CASE WHEN h.vigente_desde = '-infinity' THEN NULL ELSE h.vigente_desde::date END AS vigente_desde,
                       p.disponible_pos, p.disponible_tienda, p.exento_iva, p.activo,
                       c.activo AS categoria_activa,
                       ex.existencia,
                       EXISTS (SELECT 1 FROM escala_precio e
                               WHERE e.producto_id = p.id AND e.activo AND e.precio_unitario > h.precio) AS escala_mayor
                FROM productos p
                JOIN categorias c ON c.id = p.categoria_id
                JOIN LATERAL (SELECT hp.precio, hp.vigente_desde
                              FROM precios_producto_historial hp
                              WHERE hp.producto_id = p.id AND hp.vigente_desde < :corteExclusivo
                              ORDER BY hp.vigente_desde DESC, hp.id DESC
                              LIMIT 1) h ON TRUE
                CROSS JOIN LATERAL (
                    SELECT COALESCE(SUM(i.cantidad - COALESCE(mv.neto, 0)), 0) AS existencia
                    FROM inventario_producto i
                    LEFT JOIN LATERAL (
                        SELECT SUM(CASE m.tipo WHEN 'ENTRADA' THEN m.cantidad ELSE -m.cantidad END) AS neto
                        FROM movimientos_producto m
                        WHERE m.inventario_id = i.id AND m.fecha >= :corteExclusivo) mv ON TRUE
                    WHERE i.producto_id = p.id) ex
                WHERE TRUE
                """ + filtros + """
                ORDER BY c.nombre, p.nombre, p.id
                """, valores,
                (rs, n) -> fila(rs.getString("codigo"), rs.getString("nombre"), rs.getString("categoria"),
                        rs.getString("especialidad"), rs.getString("tipo"),
                        rs.getBigDecimal("precio"),
                        rs.getDate("vigente_desde") == null ? null : rs.getDate("vigente_desde").toLocalDate(),
                        rs.getBoolean("disponible_pos"), rs.getBoolean("disponible_tienda"),
                        rs.getBoolean("exento_iva"), rs.getBoolean("activo"),
                        rs.getBoolean("categoria_activa"), rs.getBigDecimal("existencia"),
                        rs.getBoolean("escala_mayor")));

        Map<String, Object> totales = new LinkedHashMap<>();
        totales.put("codigo", "Totales");
        totales.put("producto", filas.size() + (filas.size() == 1 ? " producto" : " productos"));
        return new DatosReporte(filas, totales);
    }

    private static Map<String, Object> fila(String codigo, String producto, String categoria, String especialidad,
                                            String tipo, BigDecimal precio, LocalDate vigenteDesde,
                                            boolean pos, boolean tienda, boolean exento, boolean activo,
                                            boolean categoriaActiva, BigDecimal existencia, boolean escalaMayor) {

        List<String> observaciones = new ArrayList<>();
        if (precio.signum() <= 0) {
            observaciones.add("Precio en cero");
        }
        if (activo && !pos && !tienda) {
            observaciones.add("Activo sin canal de venta");
        }
        if (!categoriaActiva) {
            observaciones.add("Categoría inactiva");
        }
        if (escalaMayor) {
            observaciones.add("Escala de precio mayor al precio base");
        }

        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("codigo", codigo);
        fila.put("producto", producto);
        fila.put("categoria", categoria);
        fila.put("especialidad", especialidad(especialidad));
        fila.put("tipo", "REVENTA".equals(tipo) ? "Reventa" : "Elaborado");
        fila.put("precio", precio);
        fila.put("vigenteDesde", vigenteDesde);
        fila.put("disponiblePos", sino(pos));
        fila.put("disponibleTienda", sino(tienda));
        fila.put("exentoIva", sino(exento));
        fila.put("activo", sino(activo));
        fila.put("existencia", existencia);
        fila.put("observaciones", observaciones.isEmpty() ? "Sin observaciones" : String.join("; ", observaciones));
        return fila;
    }

    private static String sino(boolean valor) {
        return valor ? "Sí" : "No";
    }

    static String especialidad(String nombre) {
        return switch (nombre) {
            case "PAN_FRANCES" -> "Pan francés";
            case "PAN_DULCE" -> "Pan dulce";
            case "REPOSTERIA" -> "Repostería";
            case "PASTELERIA" -> "Pastelería";
            case "BOCADILLOS" -> "Bocadillos";
            default -> nombre;
        };
    }
}
