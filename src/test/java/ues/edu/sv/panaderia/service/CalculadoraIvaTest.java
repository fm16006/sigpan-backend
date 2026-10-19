package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.service.CalculadoraIva.ConfiguracionIva;
import ues.edu.sv.panaderia.service.CalculadoraIva.DesgloseIva;
import ues.edu.sv.panaderia.service.CalculadoraIva.LineaIva;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CalculadoraIvaTest {

    private static final ConfiguracionIva INCLUIDO_13 = new ConfiguracionIva(true, true, new BigDecimal("13.00"));
    private static final ConfiguracionIva NO_INCLUIDO_13 = new ConfiguracionIva(true, false, new BigDecimal("13.00"));
    private static final ConfiguracionIva NO_APLICA = new ConfiguracionIva(false, true, new BigDecimal("13.00"));

    private static BigDecimal d(String valor) {
        return new BigDecimal(valor);
    }

    private static void assertMonto(String esperado, BigDecimal real) {
        assertEquals(0, d(esperado).compareTo(real), "esperado " + esperado + " pero fue " + real);
        assertEquals(2, real.scale(), "los montos van con dos decimales: " + real);
    }

    /** Dos productos gravados de $1.13 (uno por linea) y uno exento de $1.00. */
    private static final List<LineaIva> CANASTA = List.of(
            new LineaIva(d("1.13"), false), new LineaIva(d("1.13"), false), new LineaIva(d("1.00"), true));

    @Test
    @DisplayName("IVA incluido: el total no cambia y el IVA se calcula dentro del precio")
    void incluido() {
        DesgloseIva r = CalculadoraIva.calcular(INCLUIDO_13, CANASTA);

        assertMonto("2.00", r.ventasGravadas());
        assertMonto("1.00", r.ventasExentas());
        assertMonto("0.26", r.iva());
        assertMonto("3.26", r.total());
    }

    @Test
    @DisplayName("IVA no incluido: se suma al precio y el cliente paga mas que la suma de precios")
    void noIncluido() {
        DesgloseIva r = CalculadoraIva.calcular(NO_INCLUIDO_13, CANASTA);

        assertMonto("2.26", r.ventasGravadas());
        assertMonto("1.00", r.ventasExentas());
        assertMonto("0.29", r.iva());
        assertMonto("3.55", r.total());
    }

    @Test
    @DisplayName("la empresa no aplica IVA: todo es exento, iva cero y el total es la suma de lineas")
    void noAplica() {
        DesgloseIva r = CalculadoraIva.calcular(NO_APLICA, CANASTA);

        assertMonto("0.00", r.ventasGravadas());
        assertMonto("3.26", r.ventasExentas());
        assertMonto("0.00", r.iva());
        assertMonto("3.26", r.total());
    }

    @Test
    @DisplayName("no aplica IVA tampoco suma IVA aunque el modo sea no incluido")
    void noAplicaNoIncluido() {
        DesgloseIva r = CalculadoraIva.calcular(new ConfiguracionIva(false, false, d("13.00")), CANASTA);

        assertMonto("0.00", r.iva());
        assertMonto("3.26", r.total());
    }

    @Test
    @DisplayName("solo lineas exentas: no hay gravadas ni IVA en ningun modo")
    void soloExentos() {
        List<LineaIva> exentas = List.of(new LineaIva(d("2.50"), true));

        for (ConfiguracionIva cfg : List.of(INCLUIDO_13, NO_INCLUIDO_13, NO_APLICA)) {
            DesgloseIva r = CalculadoraIva.calcular(cfg, exentas);
            assertMonto("0.00", r.ventasGravadas());
            assertMonto("2.50", r.ventasExentas());
            assertMonto("0.00", r.iva());
            assertMonto("2.50", r.total());
        }
    }

    @Test
    @DisplayName("redondeo al centavo HALF_UP en el modo incluido ($1.00 al 13 %)")
    void redondeoIncluido() {
        DesgloseIva r = CalculadoraIva.calcular(INCLUIDO_13, List.of(new LineaIva(d("1.00"), false)));

        assertMonto("0.88", r.ventasGravadas()); // 0.88495 -> 0.88
        assertMonto("0.12", r.iva());
        assertMonto("1.00", r.total());
    }

    @Test
    @DisplayName("redondeo al centavo HALF_UP en el modo no incluido ($0.50 al 13 % = 0.065 -> 0.07)")
    void redondeoNoIncluido() {
        DesgloseIva r = CalculadoraIva.calcular(NO_INCLUIDO_13, List.of(new LineaIva(d("0.50"), false)));

        assertMonto("0.50", r.ventasGravadas());
        assertMonto("0.07", r.iva());
        assertMonto("0.57", r.total());
    }

    @Test
    @DisplayName("tasa distinta de 13: 10 % incluido y 16.5 % no incluido")
    void otraTasa() {
        DesgloseIva incluido = CalculadoraIva.calcular(new ConfiguracionIva(true, true, d("10.00")),
                List.of(new LineaIva(d("5.50"), false)));
        assertMonto("5.00", incluido.ventasGravadas());
        assertMonto("0.50", incluido.iva());
        assertMonto("5.50", incluido.total());

        DesgloseIva noIncluido = CalculadoraIva.calcular(new ConfiguracionIva(true, false, d("16.50")),
                List.of(new LineaIva(d("10.00"), false)));
        assertMonto("10.00", noIncluido.ventasGravadas());
        assertMonto("1.65", noIncluido.iva());
        assertMonto("11.65", noIncluido.total());
    }

    @Test
    @DisplayName("tasa cero: se cobra lo mismo y el IVA es cero")
    void tasaCero() {
        DesgloseIva r = CalculadoraIva.calcular(new ConfiguracionIva(true, false, d("0.00")),
                List.of(new LineaIva(d("4.00"), false)));

        assertMonto("4.00", r.ventasGravadas());
        assertMonto("0.00", r.iva());
        assertMonto("4.00", r.total());
    }

    @Test
    @DisplayName("canasta vacia: todo en cero")
    void vacia() {
        DesgloseIva r = CalculadoraIva.calcular(INCLUIDO_13, List.of());

        assertMonto("0.00", r.total());
        assertMonto("0.00", r.iva());
    }

    @Test
    @DisplayName("el desglose siempre cuadra: gravadas + exentas + iva = total")
    void cuadra() {
        for (ConfiguracionIva cfg : List.of(INCLUIDO_13, NO_INCLUIDO_13, NO_APLICA)) {
            DesgloseIva r = CalculadoraIva.calcular(cfg, CANASTA);
            assertEquals(0, r.ventasGravadas().add(r.ventasExentas()).add(r.iva()).compareTo(r.total()));
        }
    }

    @Test
    @DisplayName("precio unitario sin IVA solo se descuenta si el IVA aplica, va incluido y el producto no es exento")
    void precioSinIva() {
        assertEquals(0, d("1.0000").compareTo(CalculadoraIva.precioSinIva(d("1.13"), false, true, true, d("13.00"))));
        assertEquals(0, d("1.1300").compareTo(CalculadoraIva.precioSinIva(d("1.13"), true, true, true, d("13.00"))));
        assertEquals(0, d("1.1300").compareTo(CalculadoraIva.precioSinIva(d("1.13"), false, true, false, d("13.00"))));
        assertEquals(0, d("1.1300").compareTo(CalculadoraIva.precioSinIva(d("1.13"), false, false, true, d("13.00"))));
    }
}
