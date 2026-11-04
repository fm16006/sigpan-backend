package ues.edu.sv.panaderia.service;

import jakarta.persistence.EntityManager;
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
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.AnulacionVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.AperturaTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CambioCajeroRequest;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Flujo basico de venta contra PostgreSQL: turno, cobro, pedido, estados y linea inmutable. */
@SpringBootTest
@Transactional
class FlujoVentasIntegracionTest {

    @Autowired private VentaService ventaService;
    @Autowired private TurnoCajaService turnoService;
    @Autowired private HistorialVentasService historialService;
    @Autowired private AnulacionVentaService anulacionService;
    @Autowired private InventarioSucursalService inventarioSucursalService;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private InventarioProductoRepository inventarioProductoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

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
    @DisplayName("HU-68: el corte cerrado no cambia si despues se anula una venta y se consulta por filtros")
    void cortesAnteriores() throws Exception {
        TurnoCajaResponse turno = turnoService.abrir(new AperturaTurnoRequest(null, new BigDecimal("10.00")),
                cajero.getId());
        RegistroVentaRequest efectivo = canasta(2);
        efectivo.setMetodoPago("EFECTIVO");
        efectivo.setEfectivoRecibido(new BigDecimal("1.00"));
        VentaResponse venta = ventaService.registrarMostrador(efectivo, cajero.getId());
        turnoService.cerrar(turno.getId(), new CierreTurnoRequest(new BigDecimal("10.50"), null), cajero.getId(), false);

        // Anular despues del cierre no mueve el corte (DEF-17).
        jdbc.update("UPDATE ventas SET estado = 'ANULADA' WHERE id = ?", venta.getId());
        TurnoCajaResponse corte = turnoService.buscar(turno.getId(), cajero.getId(), false);
        assertEquals(1, corte.getCantidadVentas());
        assertEquals(0, new BigDecimal("1.00").compareTo(corte.getEfectivoVentas()));
        assertEquals(0, new BigDecimal("-0.50").compareTo(corte.getDiferencia()));

        LocalDate hoy = corte.getApertura().toLocalDate();
        Usuario otro = usuario("Otro cajero IT", "otro-flujo@sigpan.test", "CAJERO");
        assertEquals(1, turnoService.historial(hoy, hoy, null, null, false, 0, 20, cajero.getId(), false)
                .totalElements());
        // El cajero solo ve los suyos aunque pida los de otro.
        assertEquals(0, turnoService.historial(hoy, hoy, null, cajero.getId(), false, 0, 20, otro.getId(), false)
                .totalElements());
        assertEquals(1, turnoService.historial(hoy, hoy, corte.getCajaId(), cajero.getId(), true, 0, 20, null, true)
                .totalElements());
        assertEquals(0, turnoService.historial(hoy.plusDays(1), null, null, null, false, 0, 20, null, true)
                .totalElements());
        assertEquals(1, ventaService.ventasDeTurno(turno.getId()).size());
    }

    @Test
    @DisplayName("HU-68: el turno pasa a otro cajero sin cerrarse y las ventas siguen a nombre de quien cobro")
    void cambioDeCajero() throws Exception {
        TurnoCajaResponse turno = turnoService.abrir(new AperturaTurnoRequest(null, new BigDecimal("10.00")),
                cajero.getId());
        VentaResponse primera = ventaService.registrarMostrador(canasta(1), cajero.getId());
        Usuario relevo = usuario("Relevo IT", "relevo-flujo@sigpan.test", "CAJERO");

        TurnoCajaResponse entregado = turnoService.cambiarCajero(turno.getId(),
                new CambioCajeroRequest(relevo.getId(), "cambio de turno"), cajero.getId(), false);
        assertEquals("ABIERTO", entregado.getEstado());
        assertEquals("Relevo IT", entregado.getUsuario());
        assertEquals(1, entregado.getCambios().size());
        assertEquals("Cajero IT", entregado.getCambios().get(0).getAnterior());

        sesion(relevo, "CAJERO");
        VentaResponse segunda = ventaService.registrarMostrador(canasta(1), relevo.getId());
        assertEquals(cajero.getId(), jdbc.queryForObject(
                "SELECT usuario_id FROM ventas WHERE id = ?", Integer.class, primera.getId()));
        assertEquals(relevo.getId(), jdbc.queryForObject(
                "SELECT usuario_id FROM ventas WHERE id = ?", Integer.class, segunda.getId()));
        assertEquals(turno.getId(), jdbc.queryForObject(
                "SELECT turno_id FROM ventas WHERE id = ?", Integer.class, segunda.getId()));
        assertEquals(2, turnoService.actual(relevo.getId()).orElseThrow().getCantidadVentas());
    }

    @Test
    @DisplayName("HU-69: el historial filtra por canal, cliente y cajero, y cada rol ve solo lo suyo")
    void historialDeVentas() throws Exception {
        turnoService.abrir(new AperturaTurnoRequest(null, new BigDecimal("10.00")), cajero.getId());
        VentaResponse mostrador = ventaService.registrarMostrador(canasta(1), cajero.getId());
        VentaResponse pedido = ventaService.registrarPedido(canasta(2), cliente.getId());
        Usuario otroCajero = usuario("Otro IT", "otro-historial@sigpan.test", "CAJERO");
        LocalDate hoy = mostrador.getFecha().toLocalDate();

        HistorialVentasService.Filtros deHoy = filtros(hoy, null, null, null);
        var todo = historialService.historial(deHoy, 0, 100, null, "ADMINISTRADOR").content();
        assertTrue(todo.stream().anyMatch(v -> v.getId().equals(mostrador.getId()) && "Cajero IT".equals(v.getCajero())));
        assertTrue(todo.stream().anyMatch(v -> v.getId().equals(pedido.getId()) && "Cliente IT".equals(v.getCliente())));

        // Por cliente (nombre o correo) solo salen pedidos; por cajero, solo ventas de mostrador.
        assertEquals(List.of(pedido.getId()), ids(filtros(hoy, null, "cliente-flujo", null), null, "AUDITOR"));
        assertEquals(List.of(mostrador.getId()), ids(filtros(hoy, null, null, cajero.getId()), null, "AUDITOR"));
        assertEquals(List.of(pedido.getId()), ids(new HistorialVentasService.Filtros(hoy, hoy, "EN_LINEA", null, null,
                null, null, pedido.getId()), null, "ADMINISTRADOR"));

        // Alcance por rol: el cajero ve sus ventas de mostrador; el despachador, los pedidos.
        assertEquals(List.of(mostrador.getId()), ids(deHoy, cajero.getId(), "CAJERO"));
        assertTrue(ids(deHoy, otroCajero.getId(), "CAJERO").isEmpty());
        List<Integer> despacho = ids(deHoy, null, "DESPACHADOR");
        assertTrue(despacho.contains(pedido.getId()));
        assertTrue(!despacho.contains(mostrador.getId()));

        assertThrows(SolicitudInvalidaException.class, () -> historialService.historial(
                new HistorialVentasService.Filtros(null, null, "OTRO", null, null, null, null, null),
                0, 10, null, "ADMINISTRADOR"));

        // La anulacion dice quien anulo y quien autorizo; la cola en curso deja fuera los cancelados (DEF-19).
        entityManager.flush();
        jdbc.update("UPDATE ventas SET estado = 'ANULADA', anulada_por = ?, autorizada_por = ? WHERE id = ?",
                cajero.getId(), otroCajero.getId(), mostrador.getId());
        // El UPDATE va por JDBC: se vacia el contexto para leer lo que quedo en la base.
        entityManager.clear();
        VentaResponse anulada = ventaService.consultar(mostrador.getId());
        assertEquals("Cajero IT", anulada.getAnuladaPor());
        assertEquals("Otro IT", anulada.getAutorizadaPor());
        assertNotNull(anulada.getTurnoId());
        jdbc.update("UPDATE ventas SET estado = 'CANCELADO' WHERE id = ?", pedido.getId());
        assertTrue(ventaService.pedidosEnLinea(true).stream().noneMatch(v -> v.getId().equals(pedido.getId())));
        assertTrue(ventaService.pedidosEnLinea(false).stream().anyMatch(v -> v.getId().equals(pedido.getId())));
    }

    private static HistorialVentasService.Filtros filtros(LocalDate dia, String tipo, String cliente, Integer cajeroId) {
        return new HistorialVentasService.Filtros(dia, dia, tipo, null, cajeroId, null, cliente, null);
    }

    private List<Integer> ids(HistorialVentasService.Filtros filtros, Integer sesion, String rol) {
        return historialService.historial(filtros, 0, 100, sesion, rol).content().stream()
                .map(v -> v.getId()).filter(id -> id != null).toList();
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

    @Test
    @DisplayName("HU-31: los montos de la venta no cambian, pero la anulación sí se registra")
    void montosDeLaVentaInmutables() throws Exception {
        turnoService.abrir(new AperturaTurnoRequest(null, new BigDecimal("10.00")), cajero.getId());
        RegistroVentaRequest efectivo = canasta(4);
        efectivo.setMetodoPago("EFECTIVO");
        efectivo.setEfectivoRecibido(new BigDecimal("5.00"));
        VentaResponse venta = ventaService.registrarMostrador(efectivo, cajero.getId());
        entityManager.flush();
        // Los montos quedaron guardados desde el INSERT (no hay un UPDATE posterior que los complete).
        assertEquals(0, new BigDecimal("2.00").compareTo(jdbc.queryForObject(
                "SELECT total FROM ventas WHERE id = ?", BigDecimal.class, venta.getId())));

        // La anulacion cambia estado, motivo, fecha y responsables: el trigger la deja pasar.
        Usuario admin = usuario("Admin IT", "admin-flujo@sigpan.test", "ADMINISTRADOR");
        sesion(admin, "ADMINISTRADOR");
        anulacionService.anular(venta.getId(), new AnulacionVentaRequest("error de cobro", null, null),
                admin.getId(), true);
        entityManager.flush();
        Map<String, Object> anulada = jdbc.queryForMap(
                "SELECT estado, motivo_anulacion, anulada_por, total FROM ventas WHERE id = ?", venta.getId());
        assertEquals("ANULADA", anulada.get("estado"));
        assertEquals("error de cobro", anulada.get("motivo_anulacion"));
        assertEquals(admin.getId(), anulada.get("anulada_por"));
        assertEquals(0, new BigDecimal("2.00").compareTo((BigDecimal) anulada.get("total")));

        // Cambiar los montos falla aunque la venta ya este anulada (va al final: aborta la transaccion).
        DataAccessException error = assertThrows(DataAccessException.class,
                () -> jdbc.update("UPDATE ventas SET total = 0, iva = 0 WHERE id = ?", venta.getId()));
        assertTrue(error.getMostSpecificCause().getMessage().contains("son inmutables"));
    }

    @Test
    @DisplayName("HU-31: el pedido cambia de estado, pero su cobro y su descuento no")
    void cobroDelPedidoInmutable() throws Exception {
        VentaResponse pedido = ventaService.registrarPedido(canasta(2), cliente.getId());
        entityManager.flush();

        // Los cambios de estado del pedido siguen permitidos.
        assertEquals(1, jdbc.update("UPDATE ventas SET estado = 'CONFIRMADO' WHERE id = ?", pedido.getId()));
        DataAccessException error = assertThrows(DataAccessException.class,
                () -> jdbc.update("UPDATE ventas SET metodo_pago = 'TARJETA', descuento = 0.50 WHERE id = ?",
                        pedido.getId()));
        assertTrue(error.getMostSpecificCause().getMessage().contains("son inmutables"));
    }

    @Test
    @DisplayName("HU-31: la cabecera de la venta no se borra")
    void ventaNoSeBorra() throws Exception {
        VentaResponse pedido = ventaService.registrarPedido(canasta(1), cliente.getId());
        entityManager.flush();

        // Lo detiene el trigger (antes que la llave foranea de sus lineas).
        DataAccessException error = assertThrows(DataAccessException.class,
                () -> jdbc.update("DELETE FROM ventas WHERE id = ?", pedido.getId()));
        assertTrue(error.getMostSpecificCause().getMessage().contains("es inmutable"));
    }

    @Test
    @DisplayName("HU-36: el credito fiscal guarda los campos DTE de V43 y la linea no deja cambiar su unidad")
    void creditoFiscalConCamposDte() throws Exception {
        turnoService.abrir(new AperturaTurnoRequest(null, new BigDecimal("10.00")), cajero.getId());
        RegistroVentaRequest ccf = canasta(3);
        ccf.setTipoDte("03");
        ccf.setReceptorNombre("Distribuidora IT, S.A. de C.V.");
        ccf.setReceptorNumDocumento("06141234567890");
        ccf.setReceptorNrc("1234567");
        ccf.setReceptorCodActividad("46302");
        ccf.setReceptorDescActividad("Venta al por mayor de alimentos");
        ccf.setReceptorDepartamento("06");
        ccf.setReceptorMunicipio("14");
        ccf.setReceptorDireccion("Calle Arce 123, San Salvador");
        ccf.setReceptorTelefono("2222-3333");
        ccf.setMetodoPago("EFECTIVO");
        ccf.setEfectivoRecibido(new BigDecimal("5.00"));

        VentaResponse venta = ventaService.registrarMostrador(ccf, cajero.getId());
        entityManager.flush();

        Map<String, Object> fila = jdbc.queryForMap("""
                SELECT version_dte, ambiente, tipo_modelo, tipo_operacion, receptor_cod_actividad,
                       receptor_departamento, receptor_municipio, receptor_direccion, receptor_telefono,
                       total_letras, sello_recepcion
                FROM ventas WHERE id = ?""", venta.getId());
        assertEquals(3, ((Number) fila.get("version_dte")).intValue());
        assertEquals("00", fila.get("ambiente"));
        assertEquals(1, ((Number) fila.get("tipo_modelo")).intValue());
        assertEquals(1, ((Number) fila.get("tipo_operacion")).intValue());
        assertEquals("46302", fila.get("receptor_cod_actividad"));
        assertEquals("06", fila.get("receptor_departamento"));
        assertEquals("14", fila.get("receptor_municipio"));
        assertEquals("Calle Arce 123, San Salvador", fila.get("receptor_direccion"));
        assertEquals("2222-3333", fila.get("receptor_telefono"));
        assertEquals(TotalEnLetras.de(venta.getTotal()), fila.get("total_letras"));
        assertNull(fila.get("sello_recepcion"));

        Integer linea = venta.getDetalles().get(0).getId();
        Map<String, Object> detalle = jdbc.queryForMap(
                "SELECT tipo_item, uni_medida FROM venta_detalle WHERE id = ?", linea);
        assertEquals(1, ((Number) detalle.get("tipo_item")).intValue());
        assertEquals(59, ((Number) detalle.get("uni_medida")).intValue());
        assertThrows(DataAccessException.class,
                () -> jdbc.update("UPDATE venta_detalle SET uni_medida = 99 WHERE id = ?", linea));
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
