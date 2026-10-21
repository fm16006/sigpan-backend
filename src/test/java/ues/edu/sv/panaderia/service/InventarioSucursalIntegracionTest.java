package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contra PostgreSQL real: la panaderia opera en una sola sucursal (la principal). Los inventarios,
 * movimientos y existencias se guardan siempre en ella.
 */
@SpringBootTest
@Transactional
class InventarioSucursalIntegracionTest {

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RolRepository rolRepository;
    @Autowired
    private SucursalRepository sucursalRepository;
    @Autowired
    private CategoriaRepository categoriaRepository;
    @Autowired
    private MateriaPrimaRepository materiaPrimaRepository;
    @Autowired
    private InventarioMateriaPrimaRepository inventarioMateriaPrimaRepository;
    @Autowired
    private MateriaPrimaService materiaPrimaService;
    @Autowired
    private ProductoService productoService;
    @Autowired
    private MovimientoInventarioService movimientoService;
    @Autowired
    private InventarioSucursalService inventarioSucursalService;
    @Autowired
    private InventarioMateriaPrimaService inventarioMateriaPrimaService;

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private Sucursal principal;
    private MateriaPrimaResponse harina;
    private ProductoResponse pan;

    @BeforeEach
    void preparar() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder().nombre("Admin inventario IT")
                .email("inventario-it@sigpan.test").password("x")
                .rol(rolRepository.findByNombre("ADMINISTRADOR").orElseThrow()).build());
        Jwt jwt = new Jwt("t", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("alg", "HS256"), Map.of("sub", String.valueOf(usuario.getId())));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();

        Categoria panes = categoriaRepository.save(Categoria.builder().nombre("Panes IT").build());
        pan = productoService.crear(ProductoRequest.builder().codigo("it-pan-1").nombre("Pan IT")
                .precio(new BigDecimal("0.25")).categoriaId(panes.getId()).unidadVenta("unidad")
                .especialidad(Especialidad.BOCADILLOS).build());
        harina = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre("Harina IT")
                .descripcion("d").unidadMedida("kg").precio(BigDecimal.ONE).build());
    }

    @Test
    @DisplayName("la sucursal en operacion es la Principal sembrada por V19")
    void principalEsLaSembrada() {
        assertEquals("PRI", inventarioSucursalService.principal().getCodigo());
    }

    @Test
    @DisplayName("un articulo nuevo abre su inventario, en cero, en la sucursal principal")
    void articuloNuevoAbreEnLaPrincipal() {
        InventarioMateriaPrima fila = inventarioMateriaPrimaRepository
                .findByMateriaPrimaIdAndSucursalId(harina.getId(), principal.getId()).orElseThrow();

        assertEquals(0, fila.getCantidad().signum());
        assertEquals(principal.getId(), fila.getSucursal().getId());
    }

    @Test
    @DisplayName("la unicidad es por (articulo, sucursal): no se repite la fila")
    void unicidadPorSucursal() {
        inventarioMateriaPrimaRepository.flush();

        assertThrows(DataIntegrityViolationException.class, () -> {
            inventarioMateriaPrimaRepository.saveAndFlush(InventarioMateriaPrima.builder()
                    .materiaPrima(materiaPrimaRepository.findById(harina.getId()).orElseThrow())
                    .sucursal(principal).build());
        });
    }

    @Test
    @DisplayName("al listar existencias se abre en cero el inventario que le falte a un articulo")
    void listarCompletaLoQueFalta() {
        InventarioMateriaPrima fila = inventarioMateriaPrimaRepository
                .findByMateriaPrimaIdAndSucursalId(harina.getId(), principal.getId()).orElseThrow();
        inventarioMateriaPrimaRepository.delete(fila);
        inventarioMateriaPrimaRepository.flush();

        List<InventarioMateriaPrimaResponse> existencias = inventarioMateriaPrimaService.listar();

        assertTrue(existencias.stream().anyMatch(e -> e.getMateriaPrimaId().equals(harina.getId())
                && e.getCantidad().signum() == 0));
    }

    @Test
    @DisplayName("un movimiento por articulo usa el inventario de la principal y queda en su kardex")
    void movimientoEnLaPrincipal() throws Exception {
        movimientoService.crear(MovimientoInventarioRequest.builder()
                .materiaPrimaId(harina.getId()).tipo("ENTRADA")
                .cantidad(new BigDecimal("10")).costoInicial(new BigDecimal("1.50"))
                .documento("FAC-IT").motivo("carga inicial").build());

        assertEquals(0, new BigDecimal("10").compareTo(inventarioSucursalService.existenciaMateria(harina.getId())));
        assertEquals(0, new BigDecimal("10").compareTo(
                inventarioMateriaPrimaService.buscarPorMateriaPrima(harina.getId()).getCantidad()));

        List<MovimientoInventarioResponse> kardex = movimientoService.listarPorMateriaPrima(harina.getId());
        assertEquals(1, kardex.size());
        assertEquals("ENTRADA", kardex.get(0).getTipo());
        assertEquals(principal.getId(), inventarioMateriaPrimaRepository
                .findById(kardex.get(0).getInventarioId()).orElseThrow().getSucursal().getId());
    }

    @Test
    @DisplayName("la disponibilidad del producto es su existencia en la principal")
    void disponibilidadDelProducto() throws Exception {
        assertTrue(productoService.buscarPorId(pan.getId()).getAgotado());

        movimientoService.crear(MovimientoProductoRequest.builder()
                .productoId(pan.getId()).tipo("ENTRADA")
                .cantidad(new BigDecimal("30")).costoInicial(new BigDecimal("0.10")).build());

        ProductoResponse respuesta = productoService.buscarPorId(pan.getId());
        assertEquals(30, respuesta.getDisponible());
        assertFalse(respuesta.getAgotado());
    }
}
