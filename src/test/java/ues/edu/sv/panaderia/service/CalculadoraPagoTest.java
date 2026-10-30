package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.config.MetodoPago;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalculadoraPagoTest {

    private static final BigDecimal TOTAL = new BigDecimal("7.35");

    @Test
    @DisplayName("efectivo: calcula el cambio con dos decimales")
    void efectivoConCambio() {
        CalculadoraPago.Pago pago = CalculadoraPago.cobrar("EFECTIVO", TOTAL, new BigDecimal("10"), null);

        assertEquals(MetodoPago.EFECTIVO, pago.metodo());
        assertEquals(new BigDecimal("2.65"), pago.cambio());
        assertEquals(new BigDecimal("7.35"), pago.efectivoNeto());
    }

    @Test
    @DisplayName("efectivo: rechaza un monto menor que el total")
    void efectivoInsuficiente() {
        assertThrows(SolicitudInvalidaException.class,
                () -> CalculadoraPago.cobrar("EFECTIVO", TOTAL, new BigDecimal("7.34"), null));
    }

    @Test
    @DisplayName("sin metodo se asume efectivo exacto")
    void sinMetodo() {
        CalculadoraPago.Pago pago = CalculadoraPago.cobrar(null, TOTAL, null, null);

        assertEquals(MetodoPago.EFECTIVO, pago.metodo());
        assertEquals(new BigDecimal("0.00"), pago.cambio());
    }

    @Test
    @DisplayName("tarjeta: cubre el total y no hay cambio")
    void tarjeta() {
        CalculadoraPago.Pago pago = CalculadoraPago.cobrar("tarjeta", TOTAL, null, null);

        assertEquals(new BigDecimal("7.35"), pago.montoTarjeta());
        assertEquals(new BigDecimal("0.00"), pago.cambio());
    }

    @Test
    @DisplayName("mixto: el cambio sale solo del efectivo")
    void mixto() {
        CalculadoraPago.Pago pago = CalculadoraPago.cobrar("MIXTO", TOTAL, new BigDecimal("5.00"), new BigDecimal("3.00"));

        assertEquals(new BigDecimal("0.65"), pago.cambio());
        assertEquals(new BigDecimal("4.35"), pago.efectivoNeto());
    }

    @Test
    @DisplayName("mixto: rechaza si tarjeta mas efectivo no alcanzan o falta la tarjeta")
    void mixtoInvalido() {
        assertThrows(SolicitudInvalidaException.class,
                () -> CalculadoraPago.cobrar("MIXTO", TOTAL, new BigDecimal("1.00"), new BigDecimal("3.00")));
        assertThrows(SolicitudInvalidaException.class,
                () -> CalculadoraPago.cobrar("MIXTO", TOTAL, new BigDecimal("8.00"), null));
        assertThrows(SolicitudInvalidaException.class,
                () -> CalculadoraPago.cobrar("MIXTO", TOTAL, null, new BigDecimal("7.35")));
    }

    @Test
    @DisplayName("metodo desconocido y pedido en linea mixto se rechazan")
    void metodosInvalidos() {
        assertThrows(SolicitudInvalidaException.class, () -> CalculadoraPago.cobrar("BITCOIN", TOTAL, null, null));
        assertThrows(SolicitudInvalidaException.class, () -> CalculadoraPago.metodoPedido("MIXTO"));
        assertEquals(MetodoPago.TARJETA, CalculadoraPago.metodoPedido("TARJETA"));
    }
}
