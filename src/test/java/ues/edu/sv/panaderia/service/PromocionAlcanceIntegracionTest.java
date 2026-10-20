package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionProductoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** HU-64 contra PostgreSQL real: migracion V25, promociones existentes, motor por alcance y bitacora. */
@SpringBootTest
@Transactional
class PromocionAlcanceIntegracionTest {

    @Autowired
    private PromocionService promocionService;

    @Autowired
    private PromocionProductoService promocionProductoService;

    @Autowired
    private MotorPromocionesService motor;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void iniciarSesion() {
        Usuario usuario = usuarioRepository.save(Usuario.builder().nombre("Admin prueba")
                .email("promos-it@sigpan.test").password("x")
                .rol(rolRepository.findByNombre("ADMINISTRADOR").orElseThrow()).build());
        Jwt jwt = new Jwt("t", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("alg", "HS256"), Map.of("sub", String.valueOf(usuario.getId())));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));
    }

    @AfterEach
    void cerrarSesion() {
        SecurityContextHolder.clearContext();
    }

    private Categoria categoria(String nombre) {
        return categoriaRepository.save(Categoria.builder().nombre(nombre).build());
    }

    private Producto producto(Categoria categoria, String codigo, String precio) {
        return productoRepository.save(Producto.builder().categoria(categoria).codigo(codigo)
                .nombre("Prod " + codigo).precio(new BigDecimal(precio)).stockMinimo(0).unidadVenta("unidad")
                .especialidad(Especialidad.PAN_DULCE).build());
    }

    private PromocionRequest.PromocionRequestBuilder solicitud(String alcance) {
        return PromocionRequest.builder().nombre("Alcance IT").tipoDescuento("PORCENTAJE")
                .valorDescuento(new BigDecimal("10")).fechaInicio(LocalDate.now().minusDays(2))
                .fechaFin(LocalDate.now().plusDays(30)).alcance(alcance);
    }

    private CotizacionResponse cotizar(Producto producto, int cantidad) {
        return motor.cotizar(List.of(LineaVentaRequest.builder().productoId(producto.getId()).cantidad(cantidad).build()));
    }

    @Test
    @DisplayName("V25 crea la columna alcance con valor por defecto, su CHECK y la tabla promocion_categoria con sus llaves")
    void migracionCreaEsquema() {
        Integer columna = jdbc.queryForObject("SELECT count(*) FROM information_schema.columns WHERE "
                + "table_name = 'promociones' AND column_name = 'alcance' AND is_nullable = 'NO' "
                + "AND column_default LIKE '%PRODUCTOS%'", Integer.class);
        Integer restricciones = jdbc.queryForObject("SELECT count(*) FROM pg_constraint WHERE conname IN "
                + "('ck_promociones_alcance', 'pk_promocion_categoria', 'fk_promocion_categoria_promocion', "
                + "'fk_promocion_categoria_categoria')", Integer.class);

        assertEquals(1, columna);
        assertEquals(4, restricciones);
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO promociones (nombre, tipo, valor, fecha_inicio, fecha_fin, activo, prioridad, alcance) "
                        + "VALUES ('x', 'PORCENTAJE', 1, now(), now(), true, 0, 'OTRO')"));
    }

    @Test
    @DisplayName("una promocion anterior a la HU-64 queda en PRODUCTOS con sus productos, y la migracion se puede repetir")
    void promocionExistenteConservaSusProductos() throws Exception {
        Categoria panes = categoria("Panes alcance IT");
        Producto pan = producto(panes, "AL-PAN", "2.00");
        // Insercion como la hacia el sistema antes: sin indicar el alcance.
        Integer promocionId = jdbc.queryForObject("INSERT INTO promociones (nombre, tipo, valor, fecha_inicio, "
                + "fecha_fin, activo, prioridad) VALUES ('Vieja IT', 'PORCENTAJE', 50, ?, ?, true, 0) RETURNING id",
                Integer.class, LocalDate.now().minusDays(1), LocalDate.now().plusDays(5));
        jdbc.update("INSERT INTO promocion_producto (promocion_id, producto_id) VALUES (?, ?)", promocionId, pan.getId());

        // Repetir la migracion no rompe ni cambia nada (idempotente).
        jdbc.execute(new String(new ClassPathResource("db/migration/V25__hu64_alcance_promocion.sql")
                .getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));

        PromocionResponse respuesta = promocionService.buscarPorId(promocionId);
        assertEquals("PRODUCTOS", respuesta.getAlcance());
        assertEquals(List.of(pan.getId()), respuesta.getProductoIds());
        assertTrue(respuesta.getCategoriaIds().isEmpty());
        assertEquals(0, new BigDecimal("1.00").compareTo(cotizar(pan, 1).getDescuento()));
    }

    @Test
    @DisplayName("alcance CATEGORIAS: aplica a la categoria, tambien a un producto creado despues, y no a otras")
    void categoriaAlcanzaProductosNuevos() throws Exception {
        Categoria postres = categoria("Postres alcance IT");
        Categoria bebidas = categoria("Bebidas alcance IT");
        Producto flan = producto(postres, "AL-FLAN", "4.00");
        Producto jugo = producto(bebidas, "AL-JUGO", "4.00");

        PromocionResponse promo = promocionService.crear(solicitud("CATEGORIAS")
                .categoriaIds(List.of(postres.getId())).build());
        assertEquals(List.of("Postres alcance IT"), promo.getCategorias());

        Producto tarta = producto(postres, "AL-TARTA", "10.00"); // creado despues de la promocion

        assertEquals(0, new BigDecimal("0.40").compareTo(cotizar(flan, 1).getDescuento()));
        assertEquals(0, new BigDecimal("1.00").compareTo(cotizar(tarta, 1).getDescuento()));
        assertEquals(0, BigDecimal.ZERO.compareTo(cotizar(jugo, 1).getDescuento()));
    }

    @Test
    @DisplayName("alcance TODOS: aplica a cualquier producto, incluso uno creado despues")
    void todosAlcanzaTodo() throws Exception {
        Categoria cualquiera = categoria("Cualquiera alcance IT");
        promocionService.crear(solicitud("TODOS").build());

        Producto nuevo = producto(cualquiera, "AL-NUEVO", "10.00");

        assertEquals(0, new BigDecimal("1.00").compareTo(cotizar(nuevo, 1).getDescuento()));
    }

    @Test
    @DisplayName("alcance PRODUCTOS: solo los elegidos; cambiar a TODOS limpia los vinculos y la bitacora guarda ambos estados")
    void productosYBitacora() throws Exception {
        Categoria panes = categoria("Panes B alcance IT");
        Producto elegido = producto(panes, "AL-ELEGIDO", "10.00");
        Producto otro = producto(panes, "AL-OTRO", "10.00");

        PromocionResponse creada = promocionService.crear(solicitud("PRODUCTOS")
                .productoIds(List.of(elegido.getId())).build());

        assertEquals(0, new BigDecimal("1.00").compareTo(cotizar(elegido, 1).getDescuento()));
        assertEquals(0, BigDecimal.ZERO.compareTo(cotizar(otro, 1).getDescuento()));

        promocionService.actualizar(creada.getId(), solicitud("TODOS").build());

        Integer vinculos = jdbc.queryForObject("SELECT count(*) FROM promocion_producto WHERE promocion_id = ?",
                Integer.class, creada.getId());
        assertEquals(0, vinculos);
        assertEquals(0, new BigDecimal("1.00").compareTo(cotizar(otro, 1).getDescuento()));

        Map<String, Object> bitacora = jdbc.queryForMap("SELECT l.valor_anterior, l.valor FROM logs l "
                + "JOIN eventos e ON e.id = l.evento_id WHERE e.titulo = 'ACTUALIZACION_INFORMACION' "
                + "AND l.mensaje = 'se ha actualizado una promocion' ORDER BY l.id DESC LIMIT 1");
        assertTrue(bitacora.get("valor_anterior").toString().contains("\"alcance\":\"PRODUCTOS\""));
        assertTrue(bitacora.get("valor_anterior").toString().contains(String.valueOf(elegido.getId())));
        assertTrue(bitacora.get("valor").toString().contains("\"alcance\":\"TODOS\""));
    }

    @Test
    @DisplayName("el listado y la consulta por producto reflejan el alcance de las promociones")
    void endpointsReflejanElAlcance() throws Exception {
        Categoria postres = categoria("Postres C alcance IT");
        Producto flan = producto(postres, "AL-FLAN2", "4.00");
        PromocionResponse porCategoria = promocionService.crear(solicitud("CATEGORIAS")
                .categoriaIds(List.of(postres.getId())).build());

        List<PromocionResponse> vigentes = promocionService.listarVigentes();
        PromocionResponse vigente = vigentes.stream().filter(p -> p.getId().equals(porCategoria.getId()))
                .findFirst().orElseThrow();
        assertEquals("CATEGORIAS", vigente.getAlcance());
        assertEquals(List.of(postres.getId()), vigente.getCategoriaIds());

        List<PromocionProductoResponse> delProducto = promocionProductoService.listarPorProducto(flan.getId());
        assertTrue(delProducto.stream().anyMatch(v -> v.getPromocionId().equals(porCategoria.getId())));
        List<PromocionProductoResponse> delaPromocion = promocionProductoService.listarPorPromocion(porCategoria.getId());
        assertTrue(delaPromocion.stream().anyMatch(v -> v.getProductoId().equals(flan.getId())));
    }
}
