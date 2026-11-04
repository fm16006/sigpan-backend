package ues.edu.sv.panaderia.reportes.sumarizados;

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
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * RS-04 Resumen de descuentos otorgados frente al margen: cuanto margen cedio el negocio en descuentos, por periodo
 * y por tipo de regla (promocion, combo, mayoreo, liquidacion por sobreproduccion). Usa lo que guardo cada linea de venta (DD-09): el importe
 * antes del descuento, el descuento y la regla que lo origino ({@code regla_aplicada}, DD-04), mas el costo
 * unitario del momento. Las lineas sin descuento aparecen como "Sin descuento" para que el margen de cada periodo
 * se lea completo y la parte cedida tenga contra que compararse.
 */
@Component
@RequiredArgsConstructor
public class Rs04DescuentosFrenteAlMargen implements Reporte {

    public static final String CODIGO = "RS-04";

    public static final String AGRUPACION_MES = "MES";
    public static final String AGRUPACION_SEMANA = "SEMANA";

    static final String REGLA_PROMOCION = "PROMOCION";
    static final String REGLA_COMBO = "COMBO";
    static final String REGLA_ESCALA = "ESCALA";
    /** HU-28: descuento automatico sobre lo que sobro de la produccion del dia. */
    static final String REGLA_LIQUIDACION = "LIQUIDACION";
    /** Linea con descuento pero sin regla guardada (ventas anteriores al motor de promociones). */
    static final String REGLA_SIN_REGISTRO = "SIN_REGLA";
    static final String REGLA_NINGUNA = "NINGUNA";

    /** Orden en que se listan los tipos de regla dentro de cada periodo. */
    private static final List<String> ORDEN_REGLAS =
            List.of(REGLA_PROMOCION, REGLA_COMBO, REGLA_ESCALA, REGLA_LIQUIDACION, REGLA_SIN_REGISTRO, REGLA_NINGUNA);

    private static final List<ColumnaReporte> COLUMNAS = List.of(
            ColumnaReporte.de("periodo", "Período", TipoColumna.TEXTO, 5),
            ColumnaReporte.de("tipoRegla", "Tipo de regla", TipoColumna.TEXTO, 4),
            ColumnaReporte.de("unidades", "Unidades", TipoColumna.ENTERO),
            ColumnaReporte.de("ventasBrutas", "Ventas brutas", TipoColumna.MONEDA),
            ColumnaReporte.de("descuentos", "Descuentos", TipoColumna.MONEDA),
            ColumnaReporte.de("porcentajeDescuento", "% de descuento", TipoColumna.PORCENTAJE),
            ColumnaReporte.de("margenAntes", "Margen antes del descuento", TipoColumna.MONEDA),
            ColumnaReporte.de("margenDespues", "Margen después del descuento", TipoColumna.MONEDA),
            ColumnaReporte.de("margenCedido", "Margen cedido", TipoColumna.PORCENTAJE));

    private final ConsultasVentasBase base;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock reloj;

    private record Grupo(LocalDate inicio, String regla, long unidades, BigDecimal brutas, BigDecimal descuentos,
                         BigDecimal costo) {
    }

    @Override
    public String codigo() {
        return CODIGO;
    }

    @Override
    public DefinicionReporte definicion() {

        LocalDate hoy = LocalDate.now(reloj);
        return new DefinicionReporte(
                CODIGO,
                "Resumen de descuentos otorgados frente al margen",
                "descuentos-frente-al-margen",
                CategoriaReporte.SUMARIZADO,
                "Cuantificar cuánto margen cedió el negocio en descuentos y si los descuentos se comen el margen.",
                List.of(
                        ParametroReporte.rangoFechas("desde", "hasta", "Período",
                                hoy.withDayOfMonth(1).minusMonths(2).toString(), hoy.toString()),
                        ParametroReporte.lista("agrupacion", "Agrupar por", true, AGRUPACION_MES, List.of(
                                new OpcionParametro(AGRUPACION_MES, "Mes"),
                                new OpcionParametro(AGRUPACION_SEMANA, "Semana"))),
                        ParametroReporte.lista("tipoRegla", "Tipo de regla", false, null, List.of(
                                new OpcionParametro(REGLA_PROMOCION, "Promoción"),
                                new OpcionParametro(REGLA_COMBO, "Combo"),
                                new OpcionParametro(REGLA_ESCALA, "Mayoreo"),
                                new OpcionParametro(REGLA_LIQUIDACION, "Liquidación por sobreproducción")))
                                .conAyuda("Importes sin IVA. El costo es el que tenía cada producto al venderse.")),
                COLUMNAS,
                List.of(Roles.ADMINISTRADOR, Roles.AUDITOR),
                true,
                null);
    }

    @Override
    public DatosReporte consultar(ParametrosReporte parametros) {

        LocalDate desde = parametros.fechaObligatoria("desde");
        LocalDate hasta = parametros.fechaObligatoria("hasta");
        String agrupacion = parametros.texto("agrupacion").orElse(AGRUPACION_MES);

        ConsultaBase consulta = base.ventasNetas(new FiltroVentas(desde, hasta, null));

        StringBuilder filtro = new StringBuilder();
        parametros.texto("tipoRegla").ifPresent(tipo -> {
            filtro.append(" WHERE split_part(d.regla_aplicada, ':', 1) = :tipoRegla");
            consulta.parametros().addValue("tipoRegla", tipo);
        });

        // El grano sale de una lista cerrada (no del usuario), por eso se puede escribir en el SQL.
        String grano = AGRUPACION_SEMANA.equals(agrupacion) ? "week" : "month";

        List<Grupo> grupos = new ArrayList<>(jdbc.query(SumarizadosComunes.conVentasNetas(consulta) + """
                SELECT date_trunc('%1$s', vn.fecha)::date AS inicio,
                       CASE WHEN NULLIF(d.regla_aplicada, '') IS NOT NULL THEN split_part(d.regla_aplicada, ':', 1)
                            WHEN d.descuento > 0 THEN 'SIN_REGLA'
                            ELSE 'NINGUNA' END           AS regla,
                       SUM(d.cantidad)                   AS unidades,
                       COALESCE(SUM(%2$s), 0)            AS brutas,
                       COALESCE(SUM(%3$s), 0)            AS descuentos,
                       COALESCE(SUM(%4$s), 0)            AS costo
                FROM vn
                JOIN venta_detalle d ON d.venta_id = vn.id
                JOIN productos p ON p.id = d.producto_id
                %5$s
                %6$s
                GROUP BY 1, 2
                """.formatted(grano, SumarizadosComunes.BRUTO_SIN_IVA, SumarizadosComunes.DESCUENTO_SIN_IVA,
                        SumarizadosComunes.COSTO_LINEA, SumarizadosComunes.UNIR_COSTO_CONOCIDO, filtro),
                consulta.parametros(),
                (rs, n) -> new Grupo(
                        rs.getDate("inicio").toLocalDate(),
                        rs.getString("regla"),
                        rs.getLong("unidades"),
                        SumarizadosComunes.dos(rs.getBigDecimal("brutas")),
                        SumarizadosComunes.dos(rs.getBigDecimal("descuentos")),
                        SumarizadosComunes.dos(rs.getBigDecimal("costo")))));

        grupos.sort(Comparator.comparing(Grupo::inicio).thenComparingInt(g -> posicion(g.regla())));

        List<Map<String, Object>> filas = new ArrayList<>();
        long unidades = 0;
        BigDecimal brutas = BigDecimal.ZERO;
        BigDecimal descuentos = BigDecimal.ZERO;
        BigDecimal costo = BigDecimal.ZERO;

        for (Grupo g : grupos) {
            String periodo = AGRUPACION_SEMANA.equals(agrupacion)
                    ? SumarizadosComunes.nombreSemana(g.inicio(), desde, hasta)
                    : SumarizadosComunes.nombreMes(g.inicio());
            filas.add(fila(periodo, etiquetaRegla(g.regla()), g.unidades(), g.brutas(), g.descuentos(), g.costo()));
            unidades += g.unidades();
            brutas = brutas.add(g.brutas());
            descuentos = descuentos.add(g.descuentos());
            costo = costo.add(g.costo());
        }

        Map<String, Object> totales = fila("Totales", "Todas las reglas", unidades, brutas, descuentos, costo);
        totales.values().removeIf(Objects::isNull);
        return new DatosReporte(filas, totales);
    }

    private static int posicion(String regla) {
        int indice = ORDEN_REGLAS.indexOf(regla);
        return indice < 0 ? ORDEN_REGLAS.size() : indice;
    }

    static String etiquetaRegla(String regla) {
        return switch (regla) {
            case REGLA_PROMOCION -> "Promoción";
            case REGLA_COMBO -> "Combo";
            case REGLA_ESCALA -> "Mayoreo";
            case REGLA_LIQUIDACION -> "Liquidación por sobreproducción";
            case REGLA_SIN_REGISTRO -> "Sin regla registrada";
            case REGLA_NINGUNA -> "Sin descuento";
            default -> regla;
        };
    }

    private static Map<String, Object> fila(String periodo, String regla, long unidades, BigDecimal brutas,
                                            BigDecimal descuentos, BigDecimal costo) {

        BigDecimal margenAntes = brutas.subtract(costo);
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("periodo", periodo);
        fila.put("tipoRegla", regla);
        fila.put("unidades", unidades);
        fila.put("ventasBrutas", brutas);
        fila.put("descuentos", descuentos);
        fila.put("porcentajeDescuento", SumarizadosComunes.porcentaje(descuentos, brutas));
        fila.put("margenAntes", margenAntes);
        fila.put("margenDespues", margenAntes.subtract(descuentos));
        // Con margen nulo o negativo antes del descuento, "que parte se cedio" no tiene sentido: queda vacio.
        fila.put("margenCedido", margenAntes.signum() <= 0 ? null
                : descuentos.multiply(BigDecimal.valueOf(100)).divide(margenAntes, 2, RoundingMode.HALF_UP));
        return fila;
    }
}
