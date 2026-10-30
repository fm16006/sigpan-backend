package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.modelo.dto.response.SugerenciaResponse;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SugerenciasCanastaTest {

    private final MotorPromocionesService.Reglas reglas = new MotorPromocionesService.Reglas(List.of(),
            List.of(new MotorPromocionesService.ReglaCombo(4, new BigDecimal("2.50"), Map.of(1, 2, 2, 1))),
            List.of(new MotorPromocionesService.ReglaEscala(9, 1, 12, new BigDecimal("0.40"))));

    private List<SugerenciaResponse> sugerir(Map<Integer, Integer> canasta) {
        return SugerenciasCanasta.calcular(canasta, reglas, id -> id == 1 ? "Concha" : "Café", id -> "Desayuno");
    }

    @Test
    @DisplayName("HU-33: cerca del tramo dice cuantas unidades faltan")
    void tramoCercano() {
        SugerenciaResponse s = sugerir(Map.of(1, 10)).stream().filter(x -> x.tipo().equals("ESCALA")).findFirst().orElseThrow();

        assertEquals(2, s.faltan());
        assertEquals("Agregá 2 más de Concha y pagás $0.40 c/u.", s.mensaje());
    }

    @Test
    @DisplayName("Lejos del tramo no sugiere nada")
    void tramoLejano() {
        assertTrue(sugerir(Map.of(2, 1, 1, 1)).stream().noneMatch(s -> s.tipo().equals("ESCALA")));
    }

    @Test
    @DisplayName("HU-33: si falta un producto para el combo lo sugiere; completo ya no")
    void comboIncompleto() {
        SugerenciaResponse s = sugerir(Map.of(1, 2)).stream().filter(x -> x.tipo().equals("COMBO")).findFirst().orElseThrow();

        assertEquals(2, s.productoId());
        assertEquals(1, s.faltan());
        assertTrue(sugerir(Map.of(1, 2, 2, 1)).stream().noneMatch(x -> x.tipo().equals("COMBO")));
    }
}
