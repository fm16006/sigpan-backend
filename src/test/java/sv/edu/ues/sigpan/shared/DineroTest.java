package sv.edu.ues.sigpan.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class DineroTest {

    @Test
    void redondeaHaciaArribaEnElPuntoMedioExactoSegunHalfUp() {
        BigDecimal resultado = Dinero.redondear(new BigDecimal("10.005"));

        assertThat(resultado).isEqualByComparingTo("10.01");
    }

    @Test
    void redondeaHaciaAbajoCuandoElTercerDecimalEsMenorAlPuntoMedio() {
        BigDecimal resultado = Dinero.redondear(new BigDecimal("10.004"));

        assertThat(resultado).isEqualByComparingTo("10.00");
    }

    @Test
    void conservaDosDecimalesCuandoYaVieneConEsaEscala() {
        BigDecimal resultado = Dinero.redondear(new BigDecimal("10.00"));

        assertThat(resultado.scale()).isEqualTo(2);
        assertThat(resultado).isEqualByComparingTo("10.00");
    }

    @Test
    void completaConCerosCuandoVieneSinDecimales() {
        BigDecimal resultado = Dinero.redondear(new BigDecimal("10"));

        assertThat(resultado).isEqualByComparingTo("10.00");
        assertThat(resultado.scale()).isEqualTo(2);
    }

    @Test
    void lanzaExcepcionCuandoElMontoEsNulo() {
        assertThatThrownBy(() -> Dinero.redondear(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
