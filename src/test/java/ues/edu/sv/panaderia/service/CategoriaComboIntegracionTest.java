package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.modelo.dto.request.ComboRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CategoriaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ComboPosResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prueba contra PostgreSQL real: migracion V23, conteo de uso por categoria y combos del punto de venta. */
@SpringBootTest
@Transactional
class CategoriaComboIntegracionTest {

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private ComboService comboService;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private ComboDetalleRepository comboDetalleRepository;

    @Autowired
    private ComboRepository comboRepository;

    @Autowired
    private InventarioProductoRepository inventarioProductoRepository;

    @Autowired
    private SucursalRepository sucursalRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @BeforeEach
    void iniciarSesion() {
        Usuario usuario = usuarioRepository.save(Usuario.builder().nombre("Admin prueba")
                .email("categorias-it@sigpan.test").password("x")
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

    private Producto producto(Categoria categoria, String codigo, String precio) {
        return productoRepository.save(Producto.builder().categoria(categoria).codigo(codigo).nombre("Prod " + codigo)
                .precio(new BigDecimal(precio)).stockMinimo(0).unidadVenta("unidad")
                .especialidad(Especialidad.PAN_DULCE).build());
    }

    @Test
    @DisplayName("V23 crea la llave foranea fk_combos_categoria y la columna categoria_id")
    void migracionCreaLlaveForanea() {
        Integer restricciones = jdbc.queryForObject(
                "SELECT count(*) FROM pg_constraint WHERE conname = 'fk_combos_categoria'", Integer.class);
        Integer columnas = jdbc.queryForObject("SELECT count(*) FROM information_schema.columns "
                + "WHERE table_name = 'combos' AND column_name = 'categoria_id' AND is_nullable = 'YES'", Integer.class);

        assertEquals(1, restricciones);
        assertEquals(1, columnas);
    }

    @Test
    @DisplayName("una categoria solo con combos cuenta sus combos; otra cuenta productos; los combos sin categoria no cuentan")
    void conteoDeUsoPorCategoria() throws Exception {
        Categoria soloCombos = categoriaRepository.save(Categoria.builder().nombre("Promociones IT").build());
        Categoria conProductos = categoriaRepository.save(Categoria.builder().nombre("Pan IT").build());
        producto(conProductos, "IT-PAN", "1.00");
        Producto inactivo = producto(conProductos, "IT-VIEJO", "1.00");
        inactivo.setActivo(false);
        productoRepository.save(inactivo);

        comboService.crear(ComboRequest.builder().nombre("Combo A").precio(new BigDecimal("1.00"))
                .categoriaId(soloCombos.getId()).build());
        comboService.crear(ComboRequest.builder().nombre("Combo B").precio(new BigDecimal("1.00"))
                .categoriaId(soloCombos.getId()).build());
        comboService.crear(ComboRequest.builder().nombre("Combo C").precio(new BigDecimal("1.00")).build());

        List<CategoriaResponse> lista = categoriaService.listar();
        CategoriaResponse promos = lista.stream().filter(c -> c.getId().equals(soloCombos.getId())).findFirst().orElseThrow();
        CategoriaResponse panes = lista.stream().filter(c -> c.getId().equals(conProductos.getId())).findFirst().orElseThrow();

        assertEquals(0, promos.getProductos());
        assertEquals(2, promos.getCombos());
        assertEquals(2, promos.getCombosActivos());
        assertEquals(2, panes.getProductos());
        assertEquals(1, panes.getProductosActivos());
        assertEquals(0, panes.getCombos());
    }

    @Test
    @DisplayName("el endpoint del POS devuelve el combo con su categoria y cuantos alcanzan en la sucursal")
    void combosDelPosPorSucursal() throws Exception {
        Sucursal principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();
        Categoria promociones = categoriaRepository.save(Categoria.builder().nombre("Promociones POS IT").build());
        Producto pan = producto(promociones, "IT-P1", "1.00");
        Producto cafe = producto(promociones, "IT-P2", "2.00");
        Producto soloTienda = producto(promociones, "IT-P3", "2.00");
        soloTienda.setDisponiblePos(false);
        productoRepository.save(soloTienda);

        guardarExistencia(pan, principal, "9");
        guardarExistencia(cafe, principal, "3");

        var combo = comboService.crear(ComboRequest.builder().nombre("Desayuno IT").precio(new BigDecimal("2.50"))
                .categoriaId(promociones.getId()).build());
        var excluido = comboService.crear(ComboRequest.builder().nombre("Excluido IT").precio(new BigDecimal("2.50")).build());
        Combo comboEntidad = comboRepository.findById(combo.getId()).orElseThrow();
        Combo excluidoEntidad = comboRepository.findById(excluido.getId()).orElseThrow();
        comboDetalleRepository.save(ComboDetalle.builder().combo(comboEntidad).producto(pan).cantidad(2).build());
        comboDetalleRepository.save(ComboDetalle.builder().combo(comboEntidad).producto(cafe).cantidad(1).build());
        comboDetalleRepository.save(ComboDetalle.builder().combo(excluidoEntidad).producto(soloTienda).cantidad(1).build());

        List<ComboPosResponse> combos = comboService.listarParaPos(principal.getId(), null);

        ComboPosResponse desayuno = combos.stream().filter(c -> c.getId().equals(combo.getId())).findFirst().orElseThrow();
        assertEquals("Promociones POS IT", desayuno.getCategoria());
        assertEquals(3, desayuno.getDisponible()); // min(9/2=4, 3/1=3)
        assertEquals(2, desayuno.getLineas().size());
        assertTrue(combos.stream().noneMatch(c -> c.getId().equals(excluido.getId())));
    }

    private void guardarExistencia(Producto producto, Sucursal sucursal, String cantidad) {
        InventarioProducto inventario = inventarioProductoRepository
                .findByProductoIdAndSucursalId(producto.getId(), sucursal.getId())
                .orElseGet(() -> InventarioProducto.builder().producto(producto).sucursal(sucursal).build());
        inventario.setCantidad(new BigDecimal(cantidad));
        inventarioProductoRepository.save(inventario);
    }
}
