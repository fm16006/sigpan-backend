package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Usuario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * Doble produccion: cuatro PATCH simultaneos a TERMINADO leian la orden sin bloqueo, los cuatro la veian
 * PENDIENTE y los cuatro descargaban insumos y sumaban producto (producto +4x, 4 filas de detalle, harina descuadrada
 * contra sus lotes y el kardex). Con la orden bloqueada, uno responde 200 y los demas 409.
 */
class ConcurrenciaProduccionIntegracionTest extends TransaccionRealBase {

    @Autowired private MockMvc mvc;
    @Autowired private ProductoService productoService;
    @Autowired private MateriaPrimaService materiaPrimaService;
    @Autowired private FormulaService formulaService;
    @Autowired private FormulaDetalleService formulaDetalleService;
    @Autowired private MovimientoInventarioService movimientoInventarioService;
    @Autowired private ProduccionService produccionService;

    @AfterEach
    void cerrarSesion() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("4 PATCH simultaneos a TERMINADO: un solo 200, tres 409 y el inventario cambia una sola vez")
    void cuatroPatchSimultaneosATerminado() throws Exception {
        Usuario jefe = usuario("JEFE_PRODUCCION");
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                new Jwt("t", Instant.now(), Instant.now().plusSeconds(600), Map.of("alg", "HS256"),
                        Map.of("sub", String.valueOf(jefe.getId()))),
                List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        // 100 piezas por lote con 4 kg de harina; 50 kg en existencia; orden de 2 lotes: 8 kg y 200 piezas.
        Categoria categoria = categoriaRepository.save(Categoria.builder().nombre("Conc prod " + unico()).build());
        ProductoResponse pan = productoService.crear(ProductoRequest.builder().codigo("conc-" + unico())
                .nombre("Pan produccion conc").precio(new BigDecimal("0.15")).categoriaId(categoria.getId())
                .unidadVenta("pieza").especialidad(Especialidad.BOCADILLOS).tipo(TipoProducto.ELABORADO).build());
        MateriaPrimaResponse harina = materiaPrimaService.crear(MateriaPrimaRequest.builder()
                .nombre("Harina conc " + unico()).descripcion("Harina").unidadMedida("kg").precio(BigDecimal.ONE).build());
        FormulaResponse formula = formulaService.crear(FormulaRequest.builder().nombre("Receta conc").descripcion("Receta")
                .cantidadProduccion(new BigDecimal("100")).productoId(pan.getId()).build());
        formulaDetalleService.crear(FormulaDetalleRequest.builder().formulaId(formula.getId())
                .materiaPrimaId(harina.getId()).cantidad(new BigDecimal("4")).unidadMedida("kg").build());
        movimientoInventarioService.crear(MovimientoInventarioRequest.builder().materiaPrimaId(harina.getId())
                .tipo("ENTRADA").cantidad(new BigDecimal("50")).costoInicial(new BigDecimal("1.000"))
                .documento("FAC-" + unico()).motivo("Compra de harina").build());
        ProduccionResponse orden = produccionService.crear(ProduccionRequest.builder().productoId(pan.getId())
                .formulaId(formula.getId()).cantidad(2).fechaPlanificada(LocalDate.now()).build());
        SecurityContextHolder.clearContext();

        List<MockHttpServletResponse> respuestas = enParalelo(4, i -> () ->
                mvc.perform(patch("/producciones/{id}/estado", orden.getId()).param("estado", "TERMINADO")
                        .with(sesion(jefe, "ADMINISTRADOR"))).andReturn().getResponse());

        List<Integer> estados = respuestas.stream().map(MockHttpServletResponse::getStatus).sorted().toList();
        assertEquals(List.of(200, 409, 409, 409), estados, "estados HTTP");

        assertEquals("TERMINADO", jdbc.queryForObject(
                "SELECT estado FROM producciones WHERE id = ?", String.class, orden.getId()));
        // Producto: +200 una sola vez. Harina: -8 kg una sola vez. Una sola salida de insumo y un solo detalle.
        assertCantidad("200", jdbc.queryForObject(
                "SELECT cantidad FROM inventario_producto WHERE producto_id = ?", BigDecimal.class, pan.getId()));
        assertCantidad("42", jdbc.queryForObject(
                "SELECT cantidad FROM inventario_materia_prima WHERE materia_prima_id = ?", BigDecimal.class, harina.getId()));
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM produccion_detalle WHERE produccion_id = ?", Integer.class, orden.getId()));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM movimientos_inventario mi JOIN inventario_materia_prima im ON im.id = mi.inventario_id
                WHERE im.materia_prima_id = ? AND mi.tipo = 'SALIDA'""", Integer.class, harina.getId()));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM movimientos_producto mp JOIN inventario_producto ip ON ip.id = mp.inventario_id
                WHERE ip.producto_id = ? AND mp.tipo = 'ENTRADA'""", Integer.class, pan.getId()));
    }

    private static void assertCantidad(String esperada, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperada).compareTo(real), "esperaba " + esperada + " y fue " + real);
    }
}
