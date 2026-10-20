package ues.edu.sv.panaderia.reportes.detallados;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El texto de los valores de RD-04 es el mismo que arma la pantalla de bitácora (audit-format.ts). */
class TextoBitacoraTest {

    @Test
    @DisplayName("los mismos casos que audit-format.spec.ts: guion, escalares, objetos y texto que no es JSON")
    void comoLaPantalla() {
        assertEquals("—", TextoBitacora.formatear(null));
        assertEquals("—", TextoBitacora.formatear("   "));
        assertEquals("12.5", TextoBitacora.formatear("12.50"));
        assertEquals("ADMIN", TextoBitacora.formatear("\"ADMIN\""));
        assertEquals("estado: CANCELADO; total: 4", TextoBitacora.formatear("{\"estado\":\"CANCELADO\",\"total\":4}"));
        assertEquals("Inicio de sesión", TextoBitacora.formatear("Inicio de sesión"));
    }

    @Test
    @DisplayName("listas, anidados, nulos, booleanos y números como los escribe JavaScript")
    void masCasos() {
        assertEquals("1, 2, 3", TextoBitacora.formatear("[1,2,3]"));
        assertEquals("a: x; b: y: 1; z: —", TextoBitacora.formatear("{\"a\":\"x\",\"b\":{\"y\":1.0,\"z\":null}}"));
        assertEquals("activo: true; precio: 100", TextoBitacora.formatear("{\"activo\":true,\"precio\":100.00}"));
        assertEquals("—", TextoBitacora.formatear("null"));
        assertEquals("lineas: 1, 2", TextoBitacora.formatear("{\"lineas\":[1,2]}"));
    }

    @Test
    @DisplayName("lo que sobra después de un valor no es JSON: se devuelve el texto original, como JSON.parse")
    void noEsJson() {
        assertEquals("5 unidades", TextoBitacora.formatear("5 unidades"));
        assertEquals("{rota", TextoBitacora.formatear("{rota"));
        assertEquals("01", TextoBitacora.formatear("01"));
    }

    @Test
    @DisplayName("el id del registro auditado sale del valor posterior; si no, del anterior; solo si es un objeto con id entero")
    void idDelRegistro() {
        assertEquals(7L, TextoBitacora.idDelRegistro("{\"id\":7,\"x\":1}", null).orElseThrow());
        assertEquals(3L, TextoBitacora.idDelRegistro(null, "{\"id\":3}").orElseThrow());
        assertEquals(7L, TextoBitacora.idDelRegistro("{\"id\":7}", "{\"id\":3}").orElseThrow());
        assertTrue(TextoBitacora.idDelRegistro("12.5", "10.5").isEmpty());
        assertTrue(TextoBitacora.idDelRegistro("{\"id\":\"abc\"}", null).isEmpty());
        assertTrue(TextoBitacora.idDelRegistro("{\"id\":1.5}", null).isEmpty());
        assertTrue(TextoBitacora.idDelRegistro("no es json", null).isEmpty());
        assertTrue(TextoBitacora.idDelRegistro(null, null).isEmpty());
        assertTrue(TextoBitacora.idDelRegistro("{\"otro\":{\"id\":9}}", null).isEmpty());
    }

    @Test
    @DisplayName("RD-01 clasifica el movimiento por su motivo y junta el documento con el motivo")
    void clasificacionDelKardex() {
        assertEquals("Producción", Rd01KardexDetallado.tipoDe("Produccion #7 de Pan"));
        assertEquals("Compra", Rd01KardexDetallado.tipoDe("Compra #1 a Molinos"));
        assertEquals("Traslado", Rd01KardexDetallado.tipoDe("Traslado TRA-0001 hacia Norte"));
        assertEquals("Merma", Rd01KardexDetallado.tipoDe("Merma por humedad"));
        assertEquals("Ajuste", Rd01KardexDetallado.tipoDe("Conteo físico"));
        assertEquals("Ajuste", Rd01KardexDetallado.tipoDe(null));

        assertEquals("FAC-1 · Compra #1", Rd01KardexDetallado.origenDe("FAC-1", "Compra #1"));
        assertEquals("Compra #1", Rd01KardexDetallado.origenDe(null, "Compra #1"));
        assertEquals("FAC-1", Rd01KardexDetallado.origenDe(" FAC-1 ", " "));
        assertEquals("Sin documento ni motivo", Rd01KardexDetallado.origenDe(null, null));
    }
}
