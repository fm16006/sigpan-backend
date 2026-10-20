package ues.edu.sv.panaderia.reportes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class FormateadorValoresTest {

    @Test
    @DisplayName("las cantidades salen con 3 decimales: 0.075 kg no se redondea a 0.08")
    void cantidad() {
        assertThat(FormateadorValores.formatear(TipoColumna.CANTIDAD, new BigDecimal("0.075"))).isEqualTo("0.075");
        assertThat(FormateadorValores.formatear(TipoColumna.CANTIDAD, new BigDecimal("1250.5"))).isEqualTo("1,250.500");
    }

    @Test
    @DisplayName("los costos unitarios salen con 4 decimales: la harina por gramo no aparece en $0.00")
    void costo() {
        assertThat(FormateadorValores.formatear(TipoColumna.COSTO, new BigDecimal("0.0012"))).isEqualTo("$0.0012");
        assertThat(FormateadorValores.formatear(TipoColumna.COSTO, new BigDecimal("-1.5"))).isEqualTo("-$1.5000");
        assertThat(FormateadorValores.formatear(TipoColumna.MONEDA, new BigDecimal("0.0012"))).isEqualTo("$0.00");
    }
}
