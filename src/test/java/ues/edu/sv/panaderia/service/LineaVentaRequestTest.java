package ues.edu.sv.panaderia.service;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.excepcion.ValidacionCamposException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Limites de la cantidad de una linea, suma sin desborde y guardia de total negativo en el motor (nucleo puro). */
class LineaVentaRequestTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static int violaciones(Integer cantidad) {
        return VALIDADOR.validate(new LineaVentaRequest(1, cantidad)).size();
    }

    @Test
    @DisplayName("La cantidad de una linea va de 1 a 9999")
    void limitesDeLaCantidad() {
        assertEquals(0, violaciones(1));
        assertEquals(0, violaciones(LineaVentaRequest.CANTIDAD_MAXIMA));
        assertEquals(1, violaciones(0));
        assertEquals(1, violaciones(-5));
        assertEquals(1, violaciones(LineaVentaRequest.CANTIDAD_MAXIMA + 1));
        assertEquals(1, violaciones(Integer.MAX_VALUE));
        assertEquals(1, violaciones(null));
    }

    @Test
    @DisplayName("sumar respeta el tope y nunca desborda el entero")
    void sumarSinDesborde() {
        assertEquals(9999, LineaVentaRequest.sumar(9998, 1));
        assertEquals(9999, LineaVentaRequest.sumar(9999, 0));

        ValidacionCamposException tope = assertThrows(ValidacionCamposException.class,
                () -> LineaVentaRequest.sumar(9999, 1));
        assertTrue(tope.getErrores().containsKey("cantidad"));
        // Antes: Integer.MAX_VALUE + Integer.MAX_VALUE = -2.
        assertThrows(ValidacionCamposException.class,
                () -> LineaVentaRequest.sumar(Integer.MAX_VALUE, Integer.MAX_VALUE));
    }

    @Test
    @DisplayName("El motor no entrega una cotizacion con una linea de total negativo")
    void motorRechazaTotalNegativo() {
        // Un precio negativo (dato corrupto) era la otra via a un total negativo.
        Map<Integer, Integer> cantidades = Map.of(1, 2);
        Map<Integer, BigDecimal> precios = Map.of(1, new BigDecimal("-0.25"));
        LocalDate hoy = LocalDate.of(2026, 11, 8);

        assertThrows(SolicitudInvalidaException.class, () ->
                MotorPromocionesService.calcular(cantidades, precios, MotorPromocionesService.Reglas.vacias(), hoy));

        CotizacionResponse normal = MotorPromocionesService.calcular(cantidades, Map.of(1, new BigDecimal("0.25")),
                MotorPromocionesService.Reglas.vacias(), hoy);
        assertEquals(0, new BigDecimal("0.50").compareTo(normal.getTotal()));
        assertEquals(List.of(1), normal.getLineas().stream().map(l -> l.getProductoId()).toList());
    }
}
