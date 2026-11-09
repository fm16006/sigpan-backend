package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrato del catalogo publico: GET /productos y /productos/** no exigen sesion, asi que el costo de compra
 * (costoPromedio de los productos de reventa) no puede salir en ellos. Anonimo, cliente, cajero y despachador no
 * reciben ni el campo ni el valor; administrador, jefe de produccion, bodeguero y auditor lo siguen recibiendo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CostoCatalogoContratoIntegracionTest {

    private static final List<String> RUTAS = List.of("/productos", "/productos/activos", "/productos?tipo=REVENTA");

    @Autowired private MockMvc mvc;
    @Autowired private ProductoService productoService;
    @Autowired private MovimientoInventarioService movimientoInventarioService;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;

    private ProductoResponse gaseosa;
    private Integer categoriaId;

    @BeforeEach
    void preparar() throws Exception {
        Usuario admin = usuarioRepository.save(Usuario.builder().nombre("Admin costo").email("costo-catalogo-it@sigpan.test")
                .password("x").rol(rolRepository.findByNombre("ADMINISTRADOR").orElseThrow()).build());
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                new Jwt("t", Instant.now(), Instant.now().plusSeconds(600), Map.of("alg", "HS256"),
                        Map.of("sub", String.valueOf(admin.getId()))),
                List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        Categoria categoria = categoriaRepository.save(Categoria.builder().nombre("Costo catalogo IT").build());
        categoriaId = categoria.getId();
        gaseosa = productoService.crear(ProductoRequest.builder().codigo("it-costo-1").nombre("Gaseosa costo IT")
                .precio(new BigDecimal("1.00")).categoriaId(categoria.getId()).unidadVenta("botella")
                .especialidad(Especialidad.BOCADILLOS).tipo(TipoProducto.REVENTA).build());
        movimientoInventarioService.crear(MovimientoProductoRequest.builder().productoId(gaseosa.getId()).tipo("ENTRADA")
                .cantidad(new BigDecimal("10")).costoInicial(new BigDecimal("0.40")).motivo("Compra").build());
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private static RequestPostProcessor conRol(String rol) {
        return jwt().jwt(t -> t.subject("1").claim(SeguridadConfig.CLAIM_ROL, rol))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    /** {@code sesion} null = peticion anonima (explicita: el contexto de seguridad del hilo de la prueba no cuenta). */
    private String cuerpo(String ruta, RequestPostProcessor sesion) throws Exception {
        return mvc.perform(get(ruta).with(sesion == null ? anonymous() : sesion))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    @DisplayName("Anonimo: ninguna ruta publica del catalogo trae el campo costoPromedio ni su valor")
    void anonimoNoRecibeElCosto() throws Exception {
        List<String> rutas = new java.util.ArrayList<>(RUTAS);
        rutas.add("/productos/" + gaseosa.getId());
        rutas.add("/productos/categoria/" + categoriaId);
        for (String ruta : rutas) {
            String json = cuerpo(ruta, null);
            assertTrue(json.contains("Gaseosa costo IT"), ruta + " debe seguir listando el producto");
            assertFalse(json.contains("costoPromedio"), ruta + " expone costoPromedio: " + json);
            assertFalse(json.contains("0.4"), ruta + " expone el costo 0.4");
        }
        mvc.perform(get("/productos/{id}", gaseosa.getId()).with(anonymous()))
                .andExpect(jsonPath("$.precio").value(1.00))
                .andExpect(jsonPath("$.costoPromedio").doesNotExist());
    }

    @Test
    @DisplayName("Cliente, cajero y despachador (con sesion) tampoco lo reciben")
    void rolesSinCostosNoLoRecibe() throws Exception {
        for (String rol : List.of("CLIENTE", "CAJERO", "DESPACHADOR")) {
            for (String ruta : List.of("/productos", "/productos/" + gaseosa.getId(), "/productos/activos")) {
                assertFalse(cuerpo(ruta, conRol(rol)).contains("costoPromedio"), rol + " en " + ruta);
            }
        }
    }

    @Test
    @DisplayName("Administrador, jefe de produccion, bodeguero y auditor siguen recibiendo el costo de la reventa")
    void rolesConCostosLoRecibe() throws Exception {
        for (String rol : List.of("ADMINISTRADOR", "JEFE_PRODUCCION", "BODEGUERO", "AUDITOR")) {
            mvc.perform(get("/productos/{id}", gaseosa.getId()).with(conRol(rol)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.costoPromedio").value(0.4));
            mvc.perform(get("/productos").with(conRol(rol)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == " + gaseosa.getId() + ")].costoPromedio").value(0.4));
        }
    }
}
