package sv.edu.ues.sigpan.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Redondeo de montos de dinero según DD-08: {@link BigDecimal} con
 * {@link RoundingMode#HALF_UP} a dos decimales. Nunca {@code double} ni {@code float}.
 */
public final class Dinero {

    private static final int ESCALA = 2;

    private Dinero() {
    }

    public static BigDecimal redondear(BigDecimal monto) {
        if (monto == null) {
            throw new IllegalArgumentException("El monto a redondear no puede ser nulo");
        }
        return monto.setScale(ESCALA, RoundingMode.HALF_UP);
    }
}
