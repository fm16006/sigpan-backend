package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TotalEnLetrasTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @DisplayName("HU-36: el total en letras usa la parte entera en letras y los centavos como fraccion")
    @CsvSource(delimiter = '|', value = {
            "12.50      | DOCE 50/100 DÓLARES",
            "0.75       | CERO 75/100 DÓLARES",
            "1.00       | UN 00/100 DÓLAR",
            "1.05       | UN 05/100 DÓLAR",
            "16         | DIECISÉIS 00/100 DÓLARES",
            "21.10      | VEINTIÚN 10/100 DÓLARES",
            "31         | TREINTA Y UN 00/100 DÓLARES",
            "100        | CIEN 00/100 DÓLARES",
            "101.01     | CIENTO UN 01/100 DÓLARES",
            "1250.99    | MIL DOSCIENTOS CINCUENTA 99/100 DÓLARES",
            "21000      | VEINTIÚN MIL 00/100 DÓLARES",
            "500000     | QUINIENTOS MIL 00/100 DÓLARES",
            "1000000    | UN MILLÓN 00/100 DÓLARES",
            "2345678.90 | DOS MILLONES TRESCIENTOS CUARENTA Y CINCO MIL SEISCIENTOS SETENTA Y OCHO 90/100 DÓLARES",
            "99999999.99| NOVENTA Y NUEVE MILLONES NOVECIENTOS NOVENTA Y NUEVE MIL NOVECIENTOS NOVENTA Y NUEVE 99/100 DÓLARES"
    })
    void enLetras(String total, String esperado) {
        assertEquals(esperado, TotalEnLetras.de(new BigDecimal(total.trim())));
    }

    @Test
    @DisplayName("redondea a centavos y sin total no hay texto")
    void redondeoYNulo() {
        assertEquals("DOS 01/100 DÓLARES", TotalEnLetras.de(new BigDecimal("2.005")));
        assertNull(TotalEnLetras.de(null));
    }
}
