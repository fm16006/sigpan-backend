package ues.edu.sv.panaderia.reportes;

import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Texto de un valor segun el tipo de su columna. Lo usan el PDF y las pruebas de consistencia, de modo
 * que una cifra se lea igual en todas las salidas ($1,234.50, 12.50 %, 05/10/2026). BigDecimal con
 * HALF_UP; nunca punto flotante (DD-08).
 */
public final class FormateadorValores {

    public static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public static final DateTimeFormatter FECHA_HORA_SEGUNDOS = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private FormateadorValores() {
    }

    public static String formatear(TipoColumna tipo, Object valor) {
        if (valor == null) {
            return "";
        }
        return switch (tipo) {
            case TEXTO -> valor.toString();
            case ENTERO -> String.format(Locale.US, "%,d", ((Number) valor).longValue());
            case DECIMAL -> String.format(Locale.US, "%,.2f", aDecimal(valor));
            case CANTIDAD -> String.format(Locale.US, "%,.3f", aDecimal(valor));
            case COSTO -> {
                BigDecimal monto = aDecimal(valor);
                String texto = String.format(Locale.US, "%,.4f", monto.abs());
                yield (monto.signum() < 0 ? "-$" : "$") + texto;
            }
            case MONEDA -> {
                BigDecimal monto = aDecimal(valor);
                String texto = String.format(Locale.US, "%,.2f", monto.abs());
                yield (monto.signum() < 0 ? "-$" : "$") + texto;
            }
            case PORCENTAJE -> String.format(Locale.US, "%,.2f", aDecimal(valor)) + " %";
            case FECHA -> valor instanceof LocalDate fecha ? fecha.format(FECHA) : valor.toString();
            case FECHA_HORA -> valor instanceof LocalDateTime fecha ? fecha.format(FECHA_HORA_SEGUNDOS) : valor.toString();
        };
    }

    static BigDecimal aDecimal(Object valor) {
        return valor instanceof BigDecimal decimal ? decimal : new BigDecimal(valor.toString());
    }
}
