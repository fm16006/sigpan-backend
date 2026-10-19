package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.entity.Producto;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReglasProductoTest {

    @Test
    @DisplayName("Un producto de reventa no admite fórmula ni producción y el mensaje lo explica")
    void reventaSeRechaza() {
        Producto gaseosa = Producto.builder().id(1).nombre("Gaseosa").tipo(TipoProducto.REVENTA).build();

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> ReglasProducto.exigirElaborado(gaseosa));

        assertTrue(error.getMessage().contains("reventa"));
        assertTrue(error.getMessage().contains("Gaseosa"));
    }

    @Test
    @DisplayName("Un producto elaborado pasa la regla")
    void elaboradoPasa() {
        Producto pan = Producto.builder().id(2).nombre("Pan").build();

        assertDoesNotThrow(() -> ReglasProducto.exigirElaborado(pan));
    }
}
