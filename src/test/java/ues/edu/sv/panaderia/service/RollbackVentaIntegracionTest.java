package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

/**
 * VentaService.registrar declara JsonProcessingException (comprobada): sin rollbackFor, un fallo al serializar la
 * bitacora, despues de mover el inventario, confirmaba la transaccion a medias (venta y salida de inventario
 * guardadas, cliente con un error). Con rollbackFor = Exception.class no queda nada.
 */
class RollbackVentaIntegracionTest extends TransaccionRealBase {

    @Autowired private VentaService ventaService;
    @MockitoSpyBean private ObjectMapper objectMapper;

    @AfterEach
    void cerrarSesion() {
        SecurityContextHolder.clearContext();
    }

    /** La bitacora toma el usuario de la sesion (aqui no hay peticion HTTP: se llama al servicio directo). */
    private static void iniciarSesion(Usuario usuario) {
        Jwt jwt = new Jwt("t", Instant.now(), Instant.now().plusSeconds(600), Map.of("alg", "HS256"),
                Map.of("sub", String.valueOf(usuario.getId())));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_CLIENTE"))));
    }

    @Test
    @DisplayName("Un JsonProcessingException durante el registro deshace la venta y el movimiento de inventario")
    void fallaDeSerializacionDeshaceTodo() throws Exception {
        Usuario cliente = usuario("CLIENTE");
        iniciarSesion(cliente);
        Producto pan = productoConExistencia(5);
        RegistroVentaRequest pedido = new RegistroVentaRequest(List.of(new LineaVentaRequest(pan.getId(), 2)));
        doThrow(new JsonProcessingException("fallo simulado") { }).when(objectMapper).writeValueAsString(any());

        assertThrows(JsonProcessingException.class, () -> ventaService.registrarPedido(pedido, cliente.getId()));

        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM ventas WHERE usuario_id = ?", Integer.class, cliente.getId()));
        assertEquals(0, jdbc.queryForObject("""
                SELECT count(*) FROM movimientos_producto mp JOIN inventario_producto ip ON ip.id = mp.inventario_id
                WHERE ip.producto_id = ?""", Integer.class, pan.getId()));
        assertEquals(0, new BigDecimal("5").compareTo(jdbc.queryForObject(
                "SELECT cantidad FROM inventario_producto WHERE producto_id = ?", BigDecimal.class, pan.getId())));
    }

    @Test
    @DisplayName("Sin fallo, el mismo pedido se confirma completo (control de la prueba anterior)")
    void sinFalloSeConfirma() throws Exception {
        Usuario cliente = usuario("CLIENTE");
        iniciarSesion(cliente);
        Producto pan = productoConExistencia(5);

        VentaResponse venta = ventaService.registrarPedido(
                new RegistroVentaRequest(List.of(new LineaVentaRequest(pan.getId(), 2))), cliente.getId());

        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM ventas WHERE id = ?", Integer.class, venta.getId()));
        assertEquals(0, new BigDecimal("3").compareTo(jdbc.queryForObject(
                "SELECT cantidad FROM inventario_producto WHERE producto_id = ?", BigDecimal.class, pan.getId())));
    }
}
