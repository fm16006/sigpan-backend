package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.modelo.dto.response.AlertaReordenResponse;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventarioInsumosServiceTest {

    private final MateriaPrima harina = MateriaPrima.builder().id(1).nombre("Harina").unidadMedida("lb")
            .stockMinimo(new BigDecimal("10")).puntoReorden(new BigDecimal("25")).build();

    @Test
    @DisplayName("HU-13: sobre el punto de reorden no hay alerta")
    void sinAlerta() {
        assertNull(InventarioInsumosService.alerta(harina, new BigDecimal("30")));
    }

    @Test
    @DisplayName("HU-13: en el punto de reorden sugiere completar al doble del punto")
    void sugerencia() {
        AlertaReordenResponse alerta = InventarioInsumosService.alerta(harina, new BigDecimal("20"));

        assertFalse(alerta.critico());
        assertEquals(0, new BigDecimal("30").compareTo(alerta.sugerido()));
    }

    @Test
    @DisplayName("HU-13: bajo el minimo es critica y usa la cantidad de reorden configurada")
    void critica() {
        harina.setCantidadReorden(new BigDecimal("100"));
        AlertaReordenResponse alerta = InventarioInsumosService.alerta(harina, new BigDecimal("5"));

        assertTrue(alerta.critico());
        assertEquals(0, new BigDecimal("100").compareTo(alerta.sugerido()));
    }

    @Test
    @DisplayName("La busqueda ignora tildes")
    void tildes() {
        assertEquals("azucar morena", InventarioInsumosService.quitarTildes("azúcar morena"));
    }
}
