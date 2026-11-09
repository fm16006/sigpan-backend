package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Perdida de actualizaciones en el inventario: con el bloqueo de fila que no bloqueaba (refresh con PESSIMISTIC_WRITE
 * degradado a "follow-on locking"), 8 pedidos simultaneos de 1 unidad con existencia 5 daban 8 x 201 y stock 4.
 * Peticiones HTTP reales desde 8 hilos: exactamente 5 se aceptan y 3 se rechazan.
 */
class ConcurrenciaInventarioIntegracionTest extends TransaccionRealBase {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @Test
    @DisplayName("8 pedidos simultaneos de 1 unidad con existencia 5: 5 aceptados, 3 con 400 EXISTENCIA_INSUFICIENTE y stock final 0")
    void ochoPedidosConExistenciaCinco() throws Exception {
        Usuario cliente = usuario("CLIENTE");
        Producto pan = productoConExistencia(5);
        String cuerpo = json.writeValueAsString(new RegistroVentaRequest(List.of(new LineaVentaRequest(pan.getId(), 1))));

        List<MockHttpServletResponse> respuestas = enParalelo(8, i -> () ->
                mvc.perform(post("/ventas/pedido").contentType(MediaType.APPLICATION_JSON).content(cuerpo)
                        .with(sesion(cliente, "CLIENTE"))).andReturn().getResponse());

        long creados = respuestas.stream().filter(r -> r.getStatus() == 201).count();
        List<MockHttpServletResponse> rechazados = respuestas.stream().filter(r -> r.getStatus() != 201).toList();
        assertEquals(5, creados, "pedidos aceptados; estados: " + respuestas.stream().map(MockHttpServletResponse::getStatus).toList());
        assertEquals(3, rechazados.size());
        for (MockHttpServletResponse rechazo : rechazados) {
            JsonNode error = json.readTree(rechazo.getContentAsString());
            assertEquals(400, rechazo.getStatus(), rechazo.getContentAsString());
            assertEquals("EXISTENCIA_INSUFICIENTE", error.get("code").asText());
            assertEquals(pan.getId(), error.get("faltantes").get(0).get("productoId").asInt());
            assertEquals(1, error.get("faltantes").get(0).get("solicitado").asInt());
            assertEquals(0, error.get("faltantes").get(0).get("disponible").asInt());
        }

        // El inventario cuadra con lo vendido: ni se perdio una actualizacion ni se vendio de mas.
        assertEquals(0, new BigDecimal("0").compareTo(jdbc.queryForObject(
                "SELECT cantidad FROM inventario_producto WHERE producto_id = ?", BigDecimal.class, pan.getId())));
        assertEquals(5, jdbc.queryForObject("""
                SELECT count(*) FROM movimientos_producto mp JOIN inventario_producto ip ON ip.id = mp.inventario_id
                WHERE ip.producto_id = ? AND mp.tipo = 'SALIDA'""", Integer.class, pan.getId()));
        assertEquals(5, jdbc.queryForObject(
                "SELECT count(*) FROM ventas WHERE usuario_id = ?", Integer.class, cliente.getId()));
    }
}
