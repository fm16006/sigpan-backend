package ues.edu.sv.panaderia.reportes.sumarizados;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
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
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RS-03 Resumen de rentabilidad por producto: que productos dejan margen y cuales se venden por debajo de su costo.
 * Parte de las ventas netas de la capa base (DD-01, DD-07) y de lo que guardo cada linea de venta: el importe
 * despues del descuento y el costo unitario del momento (DD-09). El costo es el costo promedio que llevaba el
 * producto al venderse: el de la formula para los elaborados (HU-16/HU-20) y el de las compras para la reventa
 * (HU-57/HU-58). Un cambio posterior en el costo de los insumos no mueve el margen de lo ya vendido.
 */
@Component
@RequiredArgsConstructor
public class Rs03RentabilidadProducto implements Reporte {

    public static final String CODIGO = "RS-03";

    static final String ALERTA_BAJO_COSTO = "Bajo el costo";
    static final String ALERTA_SIN_COSTO = "Sin costo registrado";

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("producto", "Producto", TipoColumna.TEXTO, 5),
            ColumnaReporte.de("categoria", "Categoría", TipoColumna.TEXTO, 3),
            ColumnaReporte.de("unidades", "Unidades vendidas", TipoColumna.ENTERO),
            ColumnaReporte.de("ventaNeta", "Venta neta", TipoColumna.MONEDA),
            ColumnaReporte.de("costo", "Costo", TipoColumna.MONEDA),
            ColumnaReporte.de("margenBruto", "Margen bruto", TipoColumna.MONEDA),
            ColumnaReporte.de("margenPorcentaje", "Margen %", TipoColumna.PORCENTAJE),
            ColumnaReporte.de("participacionMargen", "Participación en el margen", TipoColumna.PORCENTAJE),
            ColumnaReporte.de("alerta", "Alerta", TipoColumna.TEXTO, 3));

    private final ConsultasVentasBase base;
    private final NamedParameterJdbcTemplate jdbc;
    private final CategoriaRepository categoriaRepository;
    private final Clock reloj;

    private record Producto(String nombre, String categoria, long unidades, BigDecimal ventaNeta, BigDecimal costo) {

        BigDecimal margen() {
            return ventaNeta.subtract(costo);
        }
    }

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);
        List<OpcionParametro> categorias = categoriaRepository.findAll().stream()
                .sorted(Comparator.comparing(Categoria::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(c -> new OpcionParametro(String.valueOf(c.getId()), c.getNombre()))
                .toList();

        return new DefinicionReporte(
                CODIGO,
                "Resumen de rentabilidad por producto",
                "rentabilidad-por-producto",
                CategoriaReporte.SUMARIZADO,
                "Ver qué productos dejan margen y detectar los que se venden por debajo de su costo.",
                List.of(
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).toString(), hoy.toString()),
                        ParametroReporte.lista("categoriaId", "Categoría", false, null, categorias)
                                .sinFiltro("Todas")
                                .conAyuda("Importes sin IVA. El costo es el que tenía cada producto al venderse.")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.AUDITOR),
                true,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        ConsultaBase consulta = base.ventasNetas(new FiltroVentas(
                parametros.fechaObligatoria("desde"), parametros.fechaObligatoria("hasta"), null));
        consulta.parametros().addValue("sinCategoria", SumarizadosComunes.SIN_CATEGORIA);

        StringBuilder filtro = new StringBuilder();
        parametros.texto("categoriaId").map(Integer::valueOf).ifPresent(id -> {
            filtro.append(" WHERE p.categoria_id = :categoriaId");
            consulta.parametros().addValue("categoriaId", id);
        });

        List<Producto> productos = new ArrayList<>(jdbc.query(SumarizadosComunes.conVentasNetas(consulta) + """
                SELECT p.id,
                       p.nombre,
                       COALESCE(c.nombre, :sinCategoria) AS categoria,
                       SUM(d.cantidad)                    AS unidades,
                       COALESCE(SUM(%1$s), 0)             AS venta_neta,
                       COALESCE(SUM(%2$s), 0)             AS costo
                FROM vn
                JOIN venta_detalle d ON d.venta_id = vn.id
                JOIN productos p ON p.id = d.producto_id
                LEFT JOIN categorias c ON c.id = p.categoria_id
                %3$s
                %4$s
                GROUP BY p.id, p.nombre, c.nombre
                """.formatted(SumarizadosComunes.NETO_SIN_IVA, SumarizadosComunes.COSTO_LINEA,
                        SumarizadosComunes.UNIR_COSTO_CONOCIDO, filtro),
                consulta.parametros(),
                (rs, n) -> new Producto(
                        rs.getString("nombre"),
                        rs.getString("categoria"),
                        rs.getLong("unidades"),
                        SumarizadosComunes.dos(rs.getBigDecimal("venta_neta")),
                        SumarizadosComunes.dos(rs.getBigDecimal("costo")))));

        // Mayor margen primero; a igual margen, por nombre para que el orden sea determinista.
        productos.sort(Comparator.comparing(Producto::margen, Comparator.reverseOrder())
                .thenComparing(Producto::nombre, String.CASE_INSENSITIVE_ORDER));

        long unidades = 0;
        BigDecimal ventaNeta = BigDecimal.ZERO;
        BigDecimal costo = BigDecimal.ZERO;
        for (Producto p : productos) {
            unidades += p.unidades();
            ventaNeta = ventaNeta.add(p.ventaNeta());
            costo = costo.add(p.costo());
        }
        BigDecimal margenTotal = ventaNeta.subtract(costo);

        List<Map<String, Object>> filas = new ArrayList<>();
        for (Producto p : productos) {
            filas.add(fila(p.nombre(), p.categoria(), p.unidades(), p.ventaNeta(), p.costo(), margenTotal,
                    alerta(p)));
        }

        Map<String, Object> totales = fila("Totales", "Todas", unidades, ventaNeta, costo, margenTotal, "");
        return new DatosReporte(filas, totales);
    }

    private static String alerta(Producto p) {
        if (p.ventaNeta().compareTo(p.costo()) < 0) {
            return ALERTA_BAJO_COSTO;
        }
        // Un costo en cero casi siempre es un costo que nadie registro, y el margen del 100 % engaña.
        return p.costo().signum() == 0 && p.ventaNeta().signum() > 0 ? ALERTA_SIN_COSTO : "";
    }

    private static Map<String, Object> fila(String producto, String categoria, long unidades, BigDecimal ventaNeta,
                                            BigDecimal costo, BigDecimal margenTotal, String alerta) {

        BigDecimal margen = ventaNeta.subtract(costo);
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("producto", producto);
        fila.put("categoria", categoria);
        fila.put("unidades", unidades);
        fila.put("ventaNeta", ventaNeta);
        fila.put("costo", costo);
        fila.put("margenBruto", margen);
        fila.put("margenPorcentaje", SumarizadosComunes.porcentaje(margen, ventaNeta));
        fila.put("participacionMargen", SumarizadosComunes.porcentaje(margen, margenTotal));
        fila.put("alerta", alerta);
        return fila;
    }
}
