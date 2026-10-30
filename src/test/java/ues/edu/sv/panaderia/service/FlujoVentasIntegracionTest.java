package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.AperturaTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CierreTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.TurnoCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Flujo basico de venta contra PostgreSQL: turno, cobro, pedido, estados y linea inmutable. */
@SpringBootTest
@Transactional
class FlujoVentasIntegracionTest {

    @Autowired private VentaService ventaService;
    @Autowired private TurnoCajaService turnoService;
    @Autowired private InventarioSucursalService inventarioSucursalService;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private InventarioProductoRepository inventarioProductoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private JdbcTemplate jdbc;

    private Usuario cajero;
    private Usuario cliente;
    private Producto pan;

    @BeforeEach
    void preparar() {
        cajero = usuario("Cajero IT", "cajero-flujo@sigpan.test", "CAJERO");
        cliente = usuario("Cliente IT", "cliente-flujo@sigpan.test", "CLIENTE");
        sesion(cajero, "CAJERO");

        Categoria categoria = categoriaRepository.save(Categoria.builder().nombre("Flujo IT").build());
        pan = productoRepository.save(Producto.builder().codigo("IT-FLUJO").nombre("Pan flujo").categoria(categoria)
                .precio(new BigDecimal("0.50")).stockMinimo(0).unidadVenta("unidad")
                .especialidad(Especialidad.PAN_DULCE).build());
        InventarioProducto inventario = inventarioSucursalService.productoEn(pan);
        inventario.setCantidad(new BigDecimal("20"));
        inventarioProductoRepository.save(inventario);
    }

    @AfterEach
    void cerrarSesion() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("HU-35 y HU-38: abrir turno, cobrar con cambio y cerrar con diferencia")
    void turnoCompleto() throws Exception {
        assertThrows(ConflictoException.class, () -> ventaService.registrarMostrador(canasta(2), cajero.getId()));

        TurnoCajaResponse turno = turnoService.abrir(new AperturaTurnoRequest(null, new BigDecimal("20.00")),
                cajero.getId());
        assertThrows(ConflictoException.class,
                () -> turnoService.abrir(new AperturaTurnoRequest(null, BigDecimal.ONE), cajero.getId()));

        RegistroVentaRequest efectivo = canasta(4);
        efectivo.setMetodoPago("EFECTIVO");
        efectivo.setEfectivoRecibido(new BigDecimal("5.00"));
        VentaResponse venta = ventaService.registrarMostrador(efectivo, cajero.getId());
        assertEquals(0, new BigDecimal("3.00").compareTo(venta.getCambio()));

        RegistroVentaRequest tarjeta = canasta(2);
        tarjeta.setMetodoPago("TARJETA");
        ventaService.registrarMostrador(tarjeta, cajero.getId());

        TurnoCajaResponse cerrado = turnoService.cerrar(turno.getId(),
                new CierreTurnoRequest(new BigDecimal("21.50"), "faltan 50 ctvs"), cajero.getId(), false);
        assertEquals(2, cerrado.getCantidadVentas());
        assertEquals(0, new BigDecimal("22.00").compareTo(cerrado.getEfectivoEsperado()));
        assertEquals(0, new BigDecimal("-0.50").compareTo(cerrado.getDiferencia()));
        assertEquals(0, new BigDecimal("1.00").compareTo(cerrado.getTarjetaVentas()));
    }

    @Test
    @DisplayName("HU-39, HU-41 y HU-42: pedido con entrega avanza hasta entregado y el cliente ve la linea de tiempo")
    void pedidoConEntrega() throws Exception {
        RegistroVentaRequest request = canasta(3);
        request.setModalidad("ENTREGA");
        request.setDireccionEntrega("Col. Centro 123");
        VentaResponse pedido = ventaService.registrarPedido(request, cliente.getId());

        Usuario despachador = usuario("Despacho IT", "despacho-flujo@sigpan.test", "DESPACHADOR");
        for (String esperado : List.of("CONFIRMADO", "EN_PREPARACION", "LISTO", "EN_RUTA", "ENTREGADO")) {
            assertEquals(esperado, ventaService.avanzarPedido(pedido.getId(), despachador.getId()).getEstado());
        }

        VentaResponse consulta = ventaService.seguimiento(pedido.getId(), "CLIENTE-FLUJO@sigpan.test");
        assertEquals(6, consulta.getHistorial().size());
        assertEquals("ENTREGADO", consulta.getHistorial().get(5).getEstado());
        assertEquals("Despacho IT", jdbc.queryForObject("""
                SELECT u.nombre FROM pedido_estado pe JOIN usuarios u ON u.id = pe.usuario_id
                WHERE pe.venta_id = ? AND pe.estado = 'EN_RUTA'""", String.class, pedido.getId()));
    }

    @Test
    @DisplayName("HU-31: la linea de venta no se puede modificar ni borrar")
    void lineaInmutable() throws Exception {
        VentaResponse pedido = ventaService.registrarPedido(canasta(1), cliente.getId());
        Integer linea = pedido.getDetalles().get(0).getId();

        assertThrows(DataAccessException.class,
                () -> jdbc.update("UPDATE venta_detalle SET descuento = 0.10 WHERE id = ?", linea));
    }

    private RegistroVentaRequest canasta(int cantidad) {
        return new RegistroVentaRequest(List.of(new LineaVentaRequest(pan.getId(), cantidad)));
    }

    private Usuario usuario(String nombre, String email, String rol) {
        return usuarioRepository.save(Usuario.builder().nombre(nombre).email(email).password("x")
                .rol(rolRepository.findByNombre(rol).orElseThrow()).build());
    }

    private static void sesion(Usuario usuario, String rol) {
        Jwt jwt = new Jwt("t", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("alg", "HS256"), Map.of("sub", String.valueOf(usuario.getId())));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }
}
