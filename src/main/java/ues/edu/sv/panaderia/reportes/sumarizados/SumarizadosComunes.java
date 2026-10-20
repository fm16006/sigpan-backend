package ues.edu.sv.panaderia.reportes.sumarizados;

import ues.edu.sv.panaderia.reportes.FormateadorValores;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.ConsultaBase;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;

/**
 * Piezas comunes de los reportes sumarizados: las lineas de las ventas netas (la capa base decide que es una
 * venta, DD-01 y DD-07), los importes de cada linea sin IVA y el texto de los periodos.
 *
 * <p>Los importes de los sumarizados son siempre SIN IVA: el IVA no es ingreso del negocio y el margen se compara
 * contra el costo, que tampoco lo lleva. Cuadran con RG-01 asi: ventas gravadas + ventas exentas. El importe de una
 * linea sale de lo que se guardo en la venta (precio publicado, descuento, si era exenta y la configuracion de IVA
 * de ese momento, DD-09), nunca de los precios vigentes hoy.</p>
 */
final class SumarizadosComunes {

    static final String[] MESES = {
            "enero", "febrero", "marzo", "abril", "mayo", "junio",
            "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
    };

    static final String SIN_CATEGORIA = "Sin categoría";

    /** Factor que saca el IVA de un importe con IVA incluido; 1 cuando la linea no lleva IVA dentro. */
    private static final String DIVISOR_IVA =
            "CASE WHEN vn.aplica_iva AND vn.iva_incluido AND NOT d.exento "
                    + "THEN 1 + vn.tasa_iva_aplicada / 100 ELSE 1 END";

    /** Precio publicado por cantidad, antes del descuento y sin IVA. */
    static final String BRUTO_SIN_IVA = "(d.subtotal / (" + DIVISOR_IVA + "))";

    /** Descuento de la linea, sin IVA. */
    static final String DESCUENTO_SIN_IVA = "(d.descuento / (" + DIVISOR_IVA + "))";

    /** Venta neta de la linea (despues del descuento), sin IVA. */
    static final String NETO_SIN_IVA = "((d.subtotal - d.descuento) / (" + DIVISOR_IVA + "))";

    /**
     * Costo de la linea: el costo unitario copiado en la venta (DD-09). Solo si la linea es anterior a que se
     * guardara el costo y no se pudo rellenar, se usa el ultimo costo conocido del producto.
     */
    static final String COSTO_LINEA = "(d.cantidad * COALESCE(d.costo_unitario, costo_conocido.costo, 0))";

    /** Une el ultimo costo registrado del producto {@code p}, usado solo cuando la linea no guardo su costo. */
    static final String UNIR_COSTO_CONOCIDO = """
            LEFT JOIN LATERAL (
                SELECT m.costo_final AS costo
                FROM movimientos_producto m
                JOIN inventario_producto ip ON ip.id = m.inventario_id
                WHERE ip.producto_id = p.id AND d.costo_unitario IS NULL
                ORDER BY m.fecha DESC, m.id DESC
                LIMIT 1
            ) costo_conocido ON TRUE
            """;

    private SumarizadosComunes() {
    }

    /** {@code WITH vn AS (...)}: las ventas netas del filtro, sin importes; las lineas se unen despues como {@code d}. */
    static String conVentasNetas(ConsultaBase base) {
        return "WITH vn AS (SELECT v.id, v.tipo, v.fecha, v.sucursal_id, v.aplica_iva, v.iva_incluido, "
                + "v.tasa_iva_aplicada " + base.desdeDondeSql() + ") ";
    }

    static BigDecimal dos(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO.setScale(2) : valor.setScale(2, RoundingMode.HALF_UP);
    }

    /** {@code parte / total * 100} con dos decimales; cero cuando no hay total. */
    static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        if (total == null || total.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return parte.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP);
    }

    static String nombreMes(LocalDate inicioDeMes) {
        String mes = MESES[inicioDeMes.getMonthValue() - 1];
        return Character.toUpperCase(mes.charAt(0)) + mes.substring(1) + " " + inicioDeMes.getYear();
    }

    /** Las semanas (lunes a domingo) se recortan al rango pedido. */
    static String nombreSemana(LocalDate inicio, LocalDate desde, LocalDate hasta) {
        LocalDate fin = inicio.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        LocalDate primero = inicio.isBefore(desde) ? desde : inicio;
        LocalDate ultimo = fin.isAfter(hasta) ? hasta : fin;
        return "Semana " + inicio.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + ": "
                + primero.format(FormateadorValores.FECHA) + " al " + ultimo.format(FormateadorValores.FECHA);
    }
}
