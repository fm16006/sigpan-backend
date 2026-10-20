package ues.edu.sv.panaderia.reportes.detallados;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.modelo.dto.request.ComboDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ComboRequest;
import ues.edu.sv.panaderia.modelo.dto.request.EscalaPrecioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboResponse;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Evento;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Log;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.EventoRepository;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.LogRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;
import ues.edu.sv.panaderia.reportes.FormateadorValores;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;
import ues.edu.sv.panaderia.service.ComboDetalleService;
import ues.edu.sv.panaderia.service.ComboService;
import ues.edu.sv.panaderia.service.EscalaPrecioService;
import ues.edu.sv.panaderia.service.FormulaDetalleService;
import ues.edu.sv.panaderia.service.FormulaService;
import ues.edu.sv.panaderia.service.MateriaPrimaService;
import ues.edu.sv.panaderia.service.MovimientoInventarioService;
import ues.edu.sv.panaderia.service.ProduccionService;
import ues.edu.sv.panaderia.service.ProductoService;
import ues.edu.sv.panaderia.service.PromocionService;
import ues.edu.sv.panaderia.service.VentaService;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Reportes detallados (HU-48) contra PostgreSQL real: RD-01 kárdex de un insumo, RD-02 orden de producción con su
 * explosión, RD-03 detalle de venta con descuentos y RD-04 bitácora de auditoría.
 *
 * <p>Los datos se arman con los servicios reales (producción, ventas con el motor de promociones, movimientos) y, donde
 * hace falta fijar fechas o casos borde, con filas escritas a mano, siempre en 2032 para no chocar con nada. Cada reporte
 * se contrasta con la pantalla que ya existe (kárdex del insumo, bitácora, la venta guardada), y su JSON, su PDF
 * y su XLSX se comparan celda por celda.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportesDetalladosIntegracionTest {

    private static final Path MUESTRAS = Path.of("D:/sigpan-wt/m-rd/muestras");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock reloj;
    @Autowired private EntityManager entityManager;

    @Autowired private RolRepository rolRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private SucursalRepository sucursalRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private MateriaPrimaRepository materiaPrimaRepository;
    @Autowired private InventarioMateriaPrimaRepository inventarioRepository;
    @Autowired private MovimientoInventarioRepository movimientoRepository;
    @Autowired private VentaRepository ventaRepository;
    @Autowired private VentaDetalleRepository ventaDetalleRepository;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private CajaRepository cajaRepository;
    @Autowired private LogRepository logRepository;
    @Autowired private EventoRepository eventoRepository;

    @Autowired private ProductoService productoService;
    @Autowired private MateriaPrimaService materiaPrimaService;
    @Autowired private FormulaService formulaService;
    @Autowired private FormulaDetalleService formulaDetalleService;
    @Autowired private ProduccionService produccionService;
    @Autowired private MovimientoInventarioService movimientoService;
    @Autowired private PromocionService promocionService;
    @Autowired private EscalaPrecioService escalaPrecioService;
    @Autowired private ComboService comboService;
    @Autowired private ComboDetalleService comboDetalleService;
    @Autowired private VentaService ventaService;

    private Usuario admin;
    private Usuario bodeguero;
    private Usuario jefe;
    private Usuario cajera;
    private Usuario cliente;
    private Sucursal principal;
    private Sucursal norte;

    @BeforeEach
    void usuarios() {
        admin = usuario("Ana Auditora", "ana.rd@reportes.test", Roles.ADMINISTRADOR, null);
        bodeguero = usuario("Beto Bodega", "beto.rd@reportes.test", Roles.BODEGUERO, null);
        jefe = usuario("Julia Jefa", "julia.rd@reportes.test", Roles.JEFE_PRODUCCION, null);
        principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();
        norte = sucursalRepository.save(Sucursal.builder().nombre("Norte RD").codigo("NRD").build());
        cajera = usuario("Carla Cajera", "carla.rd@reportes.test", Roles.CAJERO, principal);
        cliente = usuario("Cris Cliente", "cris.rd@reportes.test", Roles.CLIENTE, null);
        autenticar(admin);
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private Usuario usuario(String nombre, String email, String rol, Sucursal sucursal) {
        Rol r = rolRepository.findByNombre(rol).orElseGet(() -> rolRepository.save(Rol.builder().nombre(rol).build()));
        return usuarioRepository.save(Usuario.builder().nombre(nombre).email(email).password("x").rol(r)
                .sucursal(sucursal).build());
    }

    /** Sesión del hilo (la que usan los servicios para la bitácora y para el usuario de cada movimiento). */
    private void autenticar(Usuario usuario) {
        Jwt token = new Jwt("t", Instant.now(), Instant.now().plusSeconds(600), Map.of("alg", "HS256"),
                Map.of("sub", String.valueOf(usuario.getId())));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token,
                List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().getNombre()))));
    }

    private RequestPostProcessor como(String rol) {
        return jwt().jwt(t -> t.subject(String.valueOf(admin.getId())).claim(SeguridadConfig.CLAIM_ROL, rol))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private JsonNode ver(String url) throws Exception {
        return ver(Roles.ADMINISTRADOR, url);
    }

    private JsonNode ver(String rol, String url) throws Exception {
        entityManager.flush();
        MvcResult resultado = mvc.perform(get(url).with(como(rol))).andExpect(status().isOk()).andReturn();
        return json.readTree(resultado.getResponse().getContentAsString());
    }

    private static void assertDinero(String esperado, JsonNode valor) {
        assertNotNull(valor, "falta el valor, esperado " + esperado);
        assertEquals(0, new BigDecimal(esperado).compareTo(valor.decimalValue()),
                "esperado " + esperado + " pero fue " + valor);
    }

    private static List<JsonNode> filas(JsonNode reporte) {
        List<JsonNode> filas = new ArrayList<>();
        reporte.get("filas").forEach(filas::add);
        return filas;
    }

    private static String textoDe(JsonNode fila, String clave) {
        JsonNode valor = fila.get(clave);
        return valor == null || valor.isNull() ? null : valor.asText();
    }

    // =====================================================================================================
    //  RD-01  Kárdex detallado de un insumo
    // =====================================================================================================

    private MateriaPrima harina;
    private InventarioMateriaPrima invPrincipal;
    private InventarioMateriaPrima invNorte;

    /**
     * Harina con 100 kg en Principal y 6 kg en Norte. Los movimientos escritos suman 22.5 y 6.0: faltan 77.5 kg de
     * movimientos antiguos, que es justo el caso en que el saldo debe anclarse a la existencia actual.
     * <pre>
     *  id  fecha             suc  tipo     cant    costo   documento / motivo                         usuario
     *  m1  2032-01-05 08:00  PRI  ENTRADA  50.000  1.200   FAC-100 · Compra #1 a Molinos RD           Beto
     *  m2  2032-01-10 09:30  PRI  SALIDA   20.000  1.200   Produccion #7 de Pan francés              Ana
     *  m3  2032-01-10 09:30  PRI  ENTRADA   5.000  1.300   AJ-1 · Ajuste por conteo físico            Ana
     *  m4  2032-02-01 07:00  PRI  SALIDA   10.000  1.214   TRA-0001 · Traslado TRA-0001 hacia Norte   Beto
     *  n1  2032-02-01 07:00  NOR  ENTRADA  10.000  1.214   TRA-0001 · Traslado TRA-0001 desde ...     Beto
     *  m5  2032-02-15 12:00  PRI  SALIDA    2.500  1.214   Merma por humedad                         (sin usuario)
     *  n2  2032-02-20 10:00  NOR  SALIDA    4.000  1.214   Derrame en bodega                         Ana
     * </pre>
     */
    private void kardex() {
        SecurityContextHolder.clearContext(); // los movimientos "del sistema" no inventan un usuario
        harina = materiaPrimaRepository.save(MateriaPrima.builder().nombre("Harina RD01").unidadMedida("kg")
                .descripcion("Harina de trigo").build());
        invPrincipal = inventarioRepository.save(InventarioMateriaPrima.builder().materiaPrima(harina)
                .sucursal(principal).cantidad(new BigDecimal("100.000")).build());
        invNorte = inventarioRepository.save(InventarioMateriaPrima.builder().materiaPrima(harina)
                .sucursal(norte).cantidad(new BigDecimal("6.000")).build());

        mov(invPrincipal, "ENTRADA", "50.000", "2032-01-05T08:00", "Compra #1 a Molinos RD", "FAC-100", "1.200", "1.200", bodeguero);
        mov(invPrincipal, "SALIDA", "20.000", "2032-01-10T09:30", "Produccion #7 de Pan francés", null, "1.200", "1.200", admin);
        mov(invPrincipal, "ENTRADA", "5.000", "2032-01-10T09:30", "Ajuste por conteo físico", "AJ-1", "1.300", "1.214", admin);
        mov(invPrincipal, "SALIDA", "10.000", "2032-02-01T07:00", "Traslado TRA-0001 hacia Norte RD", "TRA-0001", "1.214", "1.214", bodeguero);
        mov(invNorte, "ENTRADA", "10.000", "2032-02-01T07:00", "Traslado TRA-0001 desde Principal", "TRA-0001", "1.214", "1.214", bodeguero);
        mov(invPrincipal, "SALIDA", "2.500", "2032-02-15T12:00", "Merma por humedad", null, "1.214", "1.214", null);
        mov(invNorte, "SALIDA", "4.000", "2032-02-20T10:00", "Derrame en bodega", null, "1.214", "1.214", admin);
        autenticar(admin);
    }

    private void mov(InventarioMateriaPrima inventario, String tipo, String cantidad, String fecha, String motivo,
                     String documento, String costoInicial, String costoFinal, Usuario usuario) {
        movimientoRepository.saveAndFlush(MovimientoInventario.builder().inventario(inventario)
                .sucursal(inventario.getSucursal()).tipo(tipo).cantidad(new BigDecimal(cantidad))
                .fecha(LocalDateTime.parse(fecha)).motivo(motivo).documento(documento)
                .costoInicial(new BigDecimal(costoInicial)).costoFinal(new BigDecimal(costoFinal))
                .usuarioId(usuario == null ? null : usuario.getId()).build());
    }

    private String rd01(String desde, String hasta, Integer sucursalId) {
        return "/reportes/RD-01?materiaPrimaId=" + harina.getId() + "&desde=" + desde + "&hasta=" + hasta
                + (sucursalId == null ? "" : "&sucursalId=" + sucursalId);
    }

    @Test
    @DisplayName("RD-01: saldo inicial, cada movimiento con su saldo acumulado, costo, valor y usuario (cifras exactas)")
    void kardexCifrasExactas() throws Exception {
        kardex();
        JsonNode r = ver(rd01("2032-01-10", "2032-02-28", null));

        assertEquals("RD-01", r.get("codigo").asText());
        List<JsonNode> f = filas(r);
        assertEquals(7, f.size());

        // Fila 0: saldo al comienzo del rango = existencia de antes del 10/01 (77.5 antiguos + m1 de 50).
        assertEquals("Saldo inicial", textoDe(f.get(0), "tipo"));
        assertEquals("2032-01-10T00:00:00", textoDe(f.get(0), "fecha"));
        assertDinero("127.500", f.get(0).get("saldo"));
        assertNull(textoDe(f.get(0), "entrada"));

        // m2: salida de producción, con el saldo corrido y el valor en negativo.
        assertEquals("2032-01-10T09:30:00", textoDe(f.get(1), "fecha"));
        assertEquals("Principal", textoDe(f.get(1), "sucursal"));
        assertEquals("Producción", textoDe(f.get(1), "tipo"));
        assertEquals("Produccion #7 de Pan francés", textoDe(f.get(1), "origen"));
        assertNull(textoDe(f.get(1), "entrada"));
        assertDinero("20.000", f.get(1).get("salida"));
        assertDinero("107.500", f.get(1).get("saldo"));
        assertDinero("1.200", f.get(1).get("costoUnitario"));
        assertDinero("-24.00", f.get(1).get("valor"));
        assertEquals("Ana Auditora", textoDe(f.get(1), "usuario"));

        // m3: misma hora que m2, el id decide el orden (como en la pantalla). Ajuste de entrada con su documento.
        assertEquals("Ajuste", textoDe(f.get(2), "tipo"));
        assertEquals("AJ-1 · Ajuste por conteo físico", textoDe(f.get(2), "origen"));
        assertDinero("5.000", f.get(2).get("entrada"));
        assertDinero("112.500", f.get(2).get("saldo"));
        assertDinero("1.300", f.get(2).get("costoUnitario"));
        assertDinero("1.214", f.get(2).get("costoPromedio"));
        assertDinero("6.50", f.get(2).get("valor"));

        // m4 y n1: el traslado sale de Principal y entra a Norte a la misma hora; el saldo del negocio no cambia.
        assertEquals("Traslado", textoDe(f.get(3), "tipo"));
        assertEquals("TRA-0001 · Traslado TRA-0001 hacia Norte RD", textoDe(f.get(3), "origen"));
        assertDinero("102.500", f.get(3).get("saldo"));
        assertDinero("-12.14", f.get(3).get("valor"));
        assertEquals("Norte RD", textoDe(f.get(4), "sucursal"));
        assertDinero("10.000", f.get(4).get("entrada"));
        assertDinero("112.500", f.get(4).get("saldo"));
        assertDinero("12.14", f.get(4).get("valor"));

        // m5: merma sin usuario; n2: salida de Norte. El saldo final es la existencia actual (100 + 6).
        assertEquals("Merma", textoDe(f.get(5), "tipo"));
        assertNull(textoDe(f.get(5), "usuario"));
        assertDinero("110.000", f.get(5).get("saldo"));
        assertDinero("-3.04", f.get(5).get("valor"));
        assertDinero("106.000", f.get(6).get("saldo"));
        assertDinero("-4.86", f.get(6).get("valor"));

        JsonNode t = r.get("totales");
        assertEquals("Totales del rango", textoDe(t, "tipo"));
        assertDinero("15.000", t.get("entrada"));
        assertDinero("36.500", t.get("salida"));
        assertDinero("106.000", t.get("saldo"));
        assertDinero("-25.40", t.get("valor"));
        // saldo inicial + entradas - salidas = saldo final
        assertEquals(0, new BigDecimal("127.500").add(new BigDecimal("15.000")).subtract(new BigDecimal("36.500"))
                .compareTo(t.get("saldo").decimalValue()));
    }

    @Test
    @DisplayName("RD-01: el saldo es el mismo que calcula la pantalla del kárdex del insumo (misma regla, anclada a la existencia)")
    void kardexCuadraConLaPantalla() throws Exception {
        kardex();

        // Lo que consume la ficha del insumo: el kárdex de todas las sucursales y la existencia total.
        JsonNode pantalla = ver("/movimientos-inventario/materia-prima/" + harina.getId() + "?todas=true");
        BigDecimal existencia = jdbc.queryForObject(
                "SELECT SUM(cantidad) FROM inventario_materia_prima WHERE materia_prima_id = ?", BigDecimal.class,
                harina.getId());
        List<Saldo> esperados = saldosDeLaPantalla(pantalla, existencia);
        assertEquals(7, esperados.size());

        List<JsonNode> f = filas(ver(rd01("2032-01-01", "2032-12-31", null)));
        assertEquals(8, f.size()); // saldo inicial + 7 movimientos
        assertDinero("77.500", f.get(0).get("saldo"));
        for (int i = 0; i < esperados.size(); i++) {
            assertDinero(esperados.get(i).saldo().toPlainString(), f.get(i + 1).get("saldo"));
            assertEquals(esperados.get(i).fecha(), textoDe(f.get(i + 1), "fecha").substring(0, 19));
        }

        // Por sucursal igual: Principal (existencia 100) y Norte (existencia 6).
        JsonNode pantallaNorte = ver("/movimientos-inventario/materia-prima/" + harina.getId() + "?sucursalId=" + norte.getId());
        List<Saldo> esperadosNorte = saldosDeLaPantalla(pantallaNorte, new BigDecimal("6.000"));
        List<JsonNode> fn = filas(ver(rd01("2032-01-01", "2032-12-31", norte.getId())));
        assertEquals(3, fn.size());
        assertDinero("0.000", fn.get(0).get("saldo"));
        assertDinero("10.000", fn.get(1).get("saldo"));
        assertDinero("6.000", fn.get(2).get("saldo"));
        assertEquals(esperadosNorte.get(1).saldo().compareTo(fn.get(2).get("saldo").decimalValue()), 0);

        List<JsonNode> fp = filas(ver(rd01("2032-01-01", "2032-12-31", principal.getId())));
        assertEquals(6, fp.size());
        assertDinero("77.500", fp.get(0).get("saldo"));
        assertDinero("100.000", fp.get(5).get("saldo"));
    }

    private record Saldo(String fecha, BigDecimal saldo) {
    }

    /** Réplica de withRunningBalance (raw-material-calc.ts): orden por fecha e id, ancla a la existencia. */
    private static List<Saldo> saldosDeLaPantalla(JsonNode movimientos, BigDecimal existencia) {
        List<JsonNode> ordenados = new ArrayList<>();
        movimientos.forEach(ordenados::add);
        ordenados.sort(Comparator.<JsonNode, String>comparing(m -> m.get("fecha").asText())
                .thenComparingInt(m -> m.get("id").asInt()));
        BigDecimal total = BigDecimal.ZERO;
        for (JsonNode m : ordenados) {
            BigDecimal cantidad = m.get("cantidad").decimalValue();
            total = total.add("ENTRADA".equals(m.get("tipo").asText()) ? cantidad : cantidad.negate());
        }
        BigDecimal saldo = existencia.subtract(total);
        List<Saldo> saldos = new ArrayList<>();
        for (JsonNode m : ordenados) {
            BigDecimal cantidad = m.get("cantidad").decimalValue();
            saldo = saldo.add("ENTRADA".equals(m.get("tipo").asText()) ? cantidad : cantidad.negate());
            saldos.add(new Saldo(m.get("fecha").asText().substring(0, 19), saldo));
        }
        return saldos;
    }

    @Test
    @DisplayName("RD-01: rango de fechas, sucursal y rango sin movimientos")
    void kardexFiltros() throws Exception {
        kardex();

        // Un solo día: el 10/01 trae m2 y m3 (a las 09:30); el saldo inicial es el de antes de ese día.
        List<JsonNode> dia = filas(ver(rd01("2032-01-10", "2032-01-10", null)));
        assertEquals(3, dia.size());
        assertDinero("127.500", dia.get(0).get("saldo"));
        assertDinero("112.500", dia.get(2).get("saldo"));

        // La medianoche del día siguiente ya no entra; la del mismo día sí.
        assertEquals(1, filas(ver(rd01("2032-02-01", "2032-02-01", principal.getId()))).size() - 1);

        // Solo Principal: sin los movimientos de Norte.
        List<JsonNode> pri = filas(ver(rd01("2032-01-10", "2032-02-28", principal.getId())));
        assertEquals(5, pri.size());
        for (JsonNode fila : pri.subList(1, pri.size())) {
            assertEquals("Principal", textoDe(fila, "sucursal"));
        }
        assertDinero("127.500", pri.get(0).get("saldo"));
        assertDinero("100.000", pri.get(4).get("saldo"));

        // Antes del primer movimiento solo hay saldo inicial (los 77.5 kg antiguos) y totales en cero.
        JsonNode antes = ver(rd01("2031-12-01", "2031-12-31", null));
        assertEquals(1, antes.get("filas").size());
        assertDinero("77.500", antes.get("filas").get(0).get("saldo"));
        assertDinero("0", antes.get("totales").get("entrada"));
        assertDinero("0", antes.get("totales").get("salida"));
        assertDinero("77.500", antes.get("totales").get("saldo"));

        // Después del último movimiento: saldo inicial = existencia actual.
        JsonNode despues = ver(rd01("2033-01-01", "2033-01-31", null));
        assertEquals(1, despues.get("filas").size());
        assertDinero("106.000", despues.get("filas").get(0).get("saldo"));

        // Un insumo sin movimientos ni inventario: saldo inicial en cero.
        MateriaPrima vacia = materiaPrimaRepository.save(MateriaPrima.builder().nombre("Sal RD01").unidadMedida("kg")
                .descripcion("Sal").build());
        JsonNode sinNada = ver("/reportes/RD-01?materiaPrimaId=" + vacia.getId() + "&desde=2032-01-01&hasta=2032-01-31");
        assertEquals(1, sinNada.get("filas").size());
        assertDinero("0", sinNada.get("filas").get(0).get("saldo"));
    }

    @Test
    @DisplayName("RD-01: el parámetro de sucursal es opcional (\"Todas\"), el insumo obligatorio y las listas salen de la base")
    void kardexContrato() throws Exception {
        kardex();
        JsonNode catalogo = ver("/reportes");
        JsonNode rd01 = null;
        for (JsonNode d : catalogo) {
            if ("RD-01".equals(d.get("codigo").asText())) {
                rd01 = d;
            }
        }
        assertNotNull(rd01);
        assertEquals("DETALLADO", rd01.get("categoria").asText());
        assertEquals("Kárdex detallado de un insumo", rd01.get("nombre").asText());
        assertEquals("materiaPrimaId", rd01.get("parametros").get(0).get("clave").asText());
        assertTrue(rd01.get("parametros").get(0).get("obligatorio").asBoolean());
        boolean estaLaHarina = false;
        for (JsonNode o : rd01.get("parametros").get(0).get("opciones")) {
            estaLaHarina |= o.get("valor").asText().equals(String.valueOf(harina.getId()))
                    && o.get("etiqueta").asText().equals("Harina RD01 (kg)");
        }
        assertTrue(estaLaHarina);
        assertEquals("RANGO_FECHAS", rd01.get("parametros").get(1).get("tipo").asText());
        assertEquals("sucursalId", rd01.get("parametros").get(2).get("clave").asText());
        assertFalse(rd01.get("parametros").get(2).get("obligatorio").asBoolean());
        assertEquals("Todas", rd01.get("parametros").get(2).get("textoSinFiltro").asText());
        assertEquals("CANTIDAD", rd01.get("columnas").get(4).get("tipo").asText());
        assertEquals("FECHA_HORA", rd01.get("columnas").get(0).get("tipo").asText());

        mvc.perform(get("/reportes/RD-01?desde=2032-01-01&hasta=2032-01-31").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.materiaPrimaId").value("Insumo es obligatorio."));
        mvc.perform(get("/reportes/RD-01?materiaPrimaId=999999&desde=2032-01-01&hasta=2032-01-31")
                        .with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.materiaPrimaId").value(org.hamcrest.Matchers.containsString("no es válida")));
        mvc.perform(get(rd01("2032-02-01", "2032-01-01", null)).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.hasta").value("La fecha final no puede ser anterior a la inicial."));
        mvc.perform(get(rd01("2032-01-01", "2032-01-31", 999999)).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sucursalId").value(org.hamcrest.Matchers.containsString("no es válida")));
    }

    @Test
    @DisplayName("RD-01: JSON, PDF y XLSX traen las mismas cifras (con tildes, 3 decimales y fecha con hora)")
    void kardexSalidasConsistentes() throws Exception {
        kardex();
        consistencia("RD-01", rd01("2032-01-10", "2032-02-28", null).substring("/reportes/RD-01".length()),
                "RD-01_kardex-detallado");
    }

    @Test
    @DisplayName("RD-01: el movimiento queda con el usuario de la sesión (también sin pasar por el reporte) y sin sesión queda vacío")
    void kardexUsuarioDelMovimiento() throws Exception {
        // Beto registra una entrada y Ana una salida a través del servicio real; luego el reporte las muestra.
        MateriaPrimaResponse levadura = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre("Levadura RD01")
                .descripcion("Levadura fresca").unidadMedida("kg").precio(BigDecimal.ONE).build());
        autenticar(bodeguero);
        movimientoService.crear(MovimientoInventarioRequest.builder().materiaPrimaId(levadura.getId())
                .tipo("ENTRADA").cantidad(new BigDecimal("8")).costoInicial(new BigDecimal("2.500"))
                .documento("FAC-LEV-1").motivo("Compra #9 a Fermentos RD").build());
        autenticar(admin);
        movimientoService.registrarAjuste(MovimientoInventarioRequest.builder().materiaPrimaId(levadura.getId())
                .tipo("SALIDA").cantidad(new BigDecimal("1.5")).motivo("Ajuste: producto vencido").build());

        LocalDate hoy = LocalDate.now(reloj);
        JsonNode r = ver("/reportes/RD-01?materiaPrimaId=" + levadura.getId() + "&desde=" + hoy.minusDays(1)
                + "&hasta=" + hoy.plusDays(1));
        List<JsonNode> f = filas(r);
        assertEquals(3, f.size());
        assertDinero("0", f.get(0).get("saldo"));
        assertEquals("Compra", textoDe(f.get(1), "tipo"));
        assertEquals("Beto Bodega", textoDe(f.get(1), "usuario"));
        assertDinero("8.000", f.get(1).get("saldo"));
        assertDinero("20.00", f.get(1).get("valor"));
        assertEquals("Ajuste", textoDe(f.get(2), "tipo"));
        assertEquals("Ana Auditora", textoDe(f.get(2), "usuario"));
        assertDinero("6.500", f.get(2).get("saldo"));
        // la salida sale al costo promedio vigente: 2.500 -> 1.5 x 2.500 = 3.75
        assertDinero("-3.75", f.get(2).get("valor"));

        SecurityContextHolder.clearContext();
        MovimientoInventario delSistema = movimientoRepository.saveAndFlush(MovimientoInventario.builder()
                .inventario(inventarioRepository.findAll().stream()
                        .filter(i -> i.getMateriaPrima().getId().equals(levadura.getId())).findFirst().orElseThrow())
                .sucursal(principal).tipo("SALIDA").cantidad(BigDecimal.ONE).motivo("Proceso del sistema").build());
        assertNull(delSistema.getUsuarioId());
    }

    // =====================================================================================================
    //  RD-02  Detalle de orden de producción con explosión de materiales
    // =====================================================================================================

    private ProduccionResponse terminada;
    private ProduccionResponse pendiente;
    private MateriaPrimaResponse harina2;
    private FormulaResponse formula2;

    /**
     * Pan RD02: la fórmula rinde 20 piezas por lote, con 2 kg de harina y 0.5 kg de azúcar y 10 % de merma esperada.
     * Una orden de 3 lotes terminada (60 piezas planificadas) y otra de 2 lotes sin terminar.
     * Costos: harina a $1.000 el kg y azúcar a $2.000 el kg.
     */
    private void produccion() throws Exception {
        Categoria categoria = categoriaRepository.save(Categoria.builder().nombre("Panes RD02").build());
        ProductoResponse pan = productoService.crear(ProductoRequest.builder().codigo("rd02-pan").nombre("Pan RD02")
                .precio(new BigDecimal("1.00")).categoriaId(categoria.getId()).unidadVenta("pieza")
                .especialidad(Especialidad.BOCADILLOS).tipo(TipoProducto.ELABORADO).build());
        harina2 = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre("Harina RD02").descripcion("Harina")
                .unidadMedida("kg").precio(BigDecimal.ONE).build());
        MateriaPrimaResponse azucar = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre("Azúcar RD02")
                .descripcion("Azúcar").unidadMedida("kg").precio(BigDecimal.ONE).build());
        formula2 = formulaService.crear(FormulaRequest.builder().nombre("Pan base RD02").descripcion("Receta del pan")
                .cantidadProduccion(new BigDecimal("20")).productoId(pan.getId()).porcentajeMerma(new BigDecimal("10")).build());
        formulaDetalleService.crear(FormulaDetalleRequest.builder().formulaId(formula2.getId())
                .materiaPrimaId(harina2.getId()).cantidad(new BigDecimal("2")).unidadMedida("kg").build());
        formulaDetalleService.crear(FormulaDetalleRequest.builder().formulaId(formula2.getId())
                .materiaPrimaId(azucar.getId()).cantidad(new BigDecimal("0.5")).unidadMedida("kg").build());

        // Cada alta es una petición distinta en producción; aquí comparten sesión y hay que releer la fórmula.
        entityManager.flush();
        entityManager.clear();
        autenticar(bodeguero);
        movimientoService.crear(MovimientoInventarioRequest.builder().materiaPrimaId(harina2.getId()).tipo("ENTRADA")
                .cantidad(new BigDecimal("50")).costoInicial(new BigDecimal("1.000")).documento("FAC-RD02-1")
                .motivo("Compra #1 a Molinos RD").build());
        movimientoService.crear(MovimientoInventarioRequest.builder().materiaPrimaId(azucar.getId()).tipo("ENTRADA")
                .cantidad(new BigDecimal("10")).costoInicial(new BigDecimal("2.000")).documento("FAC-RD02-2")
                .motivo("Compra #2 a Ingenio RD").build());
        autenticar(admin);

        terminada = produccionService.crear(ProduccionRequest.builder().productoId(pan.getId()).formulaId(formula2.getId())
                .cantidad(3).fechaPlanificada(LocalDate.of(2032, 5, 2)).comentario("Pedido de la fiesta").build(), admin.getId());
        produccionService.cambiarEstado(terminada.getId(), "TERMINADO");
        pendiente = produccionService.crear(ProduccionRequest.builder().productoId(pan.getId()).formulaId(formula2.getId())
                .cantidad(2).fechaPlanificada(LocalDate.of(2032, 5, 3)).build(), admin.getId());
    }

    private static JsonNode fila(List<JsonNode> filas, String concepto) {
        return filas.stream().filter(f -> textoDe(f, "concepto").startsWith(concepto)).findFirst()
                .orElseThrow(() -> new AssertionError("No hay una fila que empiece con «" + concepto + "»: " + filas));
    }

    @Test
    @DisplayName("RD-02: encabezado y explosión de una orden terminada con cifras exactas (planificado, producido, consumido, costo)")
    void ordenTerminada() throws Exception {
        produccion();
        JsonNode r = ver("/reportes/RD-02?numero=" + terminada.getId());
        List<JsonNode> f = filas(r);

        assertEquals("Orden de producción #" + terminada.getId() + " · Estado: TERMINADO", textoDe(f.get(0), "concepto"));
        assertEquals("Producto: Pan RD02", textoDe(f.get(1), "concepto"));
        assertEquals("Fórmula: Pan base RD02 (#" + formula2.getId() + ") · rinde 20 pieza por lote · merma esperada de proceso 10.00 %",
                textoDe(f.get(2), "concepto"));
        assertEquals("Sucursal: " + principal.getNombre(), textoDe(f.get(3), "concepto"));
        assertEquals("Cantidad planificada: 60 pieza (3 lotes × 20)", textoDe(f.get(4), "concepto"));
        assertEquals("Cantidad producida: 60 pieza", textoDe(f.get(5), "concepto"));
        assertEquals("Rendimiento: 100.00 % (producida frente a planificada)", textoDe(f.get(6), "concepto"));
        assertTrue(textoDe(f.get(7), "concepto").startsWith("Fechas: registrada "), textoDe(f.get(7), "concepto"));
        assertTrue(textoDe(f.get(7), "concepto").contains(" · planificada 02/05/2032 · terminada "), textoDe(f.get(7), "concepto"));
        // 6.600 kg de harina a $1.000 + 1.650 kg de azúcar a $2.000 = $9.90; entre 60 piezas = $0.165 -> $0.17
        assertEquals("Costo total de los insumos consumidos: $9.90 · Costo por unidad producida: $0.17",
                textoDe(f.get(8), "concepto"));
        assertEquals("Comentario: Pedido de la fiesta", textoDe(f.get(9), "concepto"));

        JsonNode harinaFila = fila(f, "Harina RD02");
        assertEquals("kg", textoDe(harinaFila, "unidad"));
        assertDinero("6.000", harinaFila.get("receta"));     // 2 kg x 3 lotes
        assertDinero("6.600", harinaFila.get("teorica"));    // con 10 % de merma
        assertDinero("6.600", harinaFila.get("consumida"));  // lo que descargó la orden
        assertDinero("0.000", harinaFila.get("diferencia"));
        assertDinero("10.00", harinaFila.get("mermaReal"));
        assertDinero("1.000", harinaFila.get("costoUnitario"));
        assertDinero("6.60", harinaFila.get("costo"));

        JsonNode azucarFila = fila(f, "Azúcar RD02");
        assertDinero("1.500", azucarFila.get("receta"));
        assertDinero("1.650", azucarFila.get("teorica"));
        assertDinero("1.650", azucarFila.get("consumida"));
        assertDinero("0.000", azucarFila.get("diferencia"));
        assertDinero("2.000", azucarFila.get("costoUnitario"));
        assertDinero("3.30", azucarFila.get("costo"));

        assertDinero("9.90", r.get("totales").get("costo"));
        assertEquals("Costo total consumido", textoDe(r.get("totales"), "concepto"));
        // el total del detalle es la suma de los costos por insumo
        assertEquals(0, harinaFila.get("costo").decimalValue().add(azucarFila.get("costo").decimalValue())
                .compareTo(r.get("totales").get("costo").decimalValue()));
    }

    @Test
    @DisplayName("RD-02: una orden sin terminar muestra lo planificado y la explosión, sin consumo ni costo")
    void ordenPendiente() throws Exception {
        produccion();
        JsonNode r = ver("/reportes/RD-02?numero=" + pendiente.getId());
        List<JsonNode> f = filas(r);

        assertEquals("Orden de producción #" + pendiente.getId() + " · Estado: PENDIENTE", textoDe(f.get(0), "concepto"));
        assertEquals("Cantidad planificada: 40 pieza (2 lotes × 20)", textoDe(f.get(4), "concepto"));
        assertEquals("Cantidad producida: 0 pieza (la orden no está terminada: no ha producido ni consumido)",
                textoDe(f.get(5), "concepto"));
        assertEquals("Rendimiento: 0.00 % (producida frente a planificada)", textoDe(f.get(6), "concepto"));

        JsonNode harinaFila = fila(f, "Harina RD02");
        assertDinero("4.000", harinaFila.get("receta"));
        assertDinero("4.400", harinaFila.get("teorica"));
        assertNull(textoDe(harinaFila, "consumida"));
        assertNull(textoDe(harinaFila, "diferencia"));
        assertNull(textoDe(harinaFila, "costo"));
        assertTrue(r.get("totales").isNull());
        // la orden pendiente no tocó el inventario
        assertDinero("43.400", ver(rd01Harina2()).get("totales").get("saldo"));
    }

    private String rd01Harina2() {
        LocalDate hoy = LocalDate.now(reloj);
        return "/reportes/RD-01?materiaPrimaId=" + harina2.getId() + "&desde=" + hoy.minusDays(1) + "&hasta=" + hoy.plusDays(1);
    }

    @Test
    @DisplayName("RD-02: lo consumido y su costo son los registrados al terminar; cambiar la fórmula o el costo después no los altera (DD-03)")
    void ordenNoSeRecalcula() throws Exception {
        produccion();
        // Después de terminar: la harina sube de precio (nueva compra a $3.000) y la fórmula pasa a 5 kg de harina.
        autenticar(bodeguero);
        movimientoService.crear(MovimientoInventarioRequest.builder().materiaPrimaId(harina2.getId()).tipo("ENTRADA")
                .cantidad(new BigDecimal("10")).costoInicial(new BigDecimal("3.000")).documento("FAC-RD02-3")
                .motivo("Compra #3 a Molinos RD").build());
        autenticar(admin);
        entityManager.flush();
        jdbc.update("UPDATE formula_detalle SET cantidad = 5 WHERE formula_id = ? AND materia_prima_id = ?",
                formula2.getId(), harina2.getId());
        entityManager.clear(); // lo que leen las consultas es lo que hay en la base, no lo que quedó en caché

        List<JsonNode> f = filas(ver("/reportes/RD-02?numero=" + terminada.getId()));
        JsonNode harinaFila = fila(f, "Harina RD02");
        assertDinero("6.600", harinaFila.get("consumida"));
        assertDinero("1.000", harinaFila.get("costoUnitario"));
        assertDinero("6.60", harinaFila.get("costo"));
        // la explosión sí es la de la fórmula de ahora: la diferencia delata el cambio
        assertDinero("16.500", harinaFila.get("teorica"));
        assertDinero("-9.900", harinaFila.get("diferencia"));
    }

    @Test
    @DisplayName("RD-02: la orden que no existe responde 404 y el número se valida")
    void ordenValidacion() throws Exception {
        mvc.perform(get("/reportes/RD-02?numero=99999999").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/reportes/RD-02").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.numero").value("Número de orden es obligatorio."));
        mvc.perform(get("/reportes/RD-02?numero=0").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.numero").value("Número de orden no puede ser menor que 1."));
        mvc.perform(get("/reportes/RD-02?numero=abc").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.numero").value("Número de orden debe ser un número entero."));
    }

    @Test
    @DisplayName("RD-02: JSON, PDF y XLSX traen las mismas cifras en la orden terminada y en la pendiente")
    void ordenSalidasConsistentes() throws Exception {
        produccion();
        consistencia("RD-02", "?numero=" + terminada.getId(), "RD-02_orden-produccion_terminada");
        consistencia("RD-02", "?numero=" + pendiente.getId(), "RD-02_orden-produccion_pendiente");
    }

    @Test
    @DisplayName("RD-02: el kárdex RD-01 del insumo muestra la salida de la orden: una cifra se rastrea hasta su origen")
    void ordenSeRastreaEnElKardex() throws Exception {
        produccion();
        JsonNode r = ver(rd01Harina2());
        List<JsonNode> f = filas(r);
        JsonNode salida = f.stream().filter(x -> "Producción".equals(textoDe(x, "tipo"))).findFirst().orElseThrow();
        assertEquals("Produccion #" + terminada.getId() + " de Pan RD02", textoDe(salida, "origen"));
        assertDinero("6.600", salida.get("salida"));
        assertDinero("-6.60", salida.get("valor"));
        // lo mismo que RD-02 dice haber consumido
        assertDinero("6.600", fila(filas(ver("/reportes/RD-02?numero=" + terminada.getId())), "Harina RD02").get("consumida"));
        assertEquals("Ana Auditora", textoDe(salida, "usuario"));
        assertEquals("Beto Bodega", textoDe(f.get(1), "usuario"));
    }

    // =====================================================================================================
    //  RD-03  Detalle de venta con descuentos aplicados
    // =====================================================================================================

    private ProductoResponse pan3;
    private ProductoResponse cafe3;
    private VentaResponse ventaCombo;
    private VentaResponse ventaEscala;
    private VentaResponse ventaPromocion;
    private VentaResponse pedido;
    private Integer promocionId;
    private Integer comboId;
    private Integer escalaId;

    /**
     * Ventas hechas con el motor real. Pan $1.00 y Café $2.50; promoción del 10 % en el pan, mayoreo del café desde
     * 12 u a $2.00 y combo «Desayuno RD03» (2 panes + 1 café a $2.40).
     */
    private void ventas() throws Exception {
        Categoria categoria = categoriaRepository.save(Categoria.builder().nombre("Desayunos RD03").build());
        pan3 = productoService.crear(ProductoRequest.builder().codigo("rd03-pan").nombre("Pan RD03")
                .precio(new BigDecimal("1.00")).categoriaId(categoria.getId()).unidadVenta("pieza")
                .especialidad(Especialidad.BOCADILLOS).tipo(TipoProducto.ELABORADO).build());
        cafe3 = productoService.crear(ProductoRequest.builder().codigo("rd03-cafe").nombre("Café RD03")
                .precio(new BigDecimal("2.50")).categoriaId(categoria.getId()).unidadVenta("taza")
                .especialidad(Especialidad.BOCADILLOS).tipo(TipoProducto.ELABORADO).build());
        for (ProductoResponse p : List.of(pan3, cafe3)) {
            movimientoService.crear(MovimientoProductoRequest.builder().productoId(p.getId()).tipo("ENTRADA")
                    .cantidad(new BigDecimal("500")).costoInicial(new BigDecimal("0.400")).motivo("Existencia RD03").build());
        }
        LocalDate hoy = LocalDate.now(reloj);
        promocionId = promocionService.crear(PromocionRequest.builder().nombre("Mañana de pan RD03")
                .tipoDescuento("PORCENTAJE").valorDescuento(new BigDecimal("10")).fechaInicio(hoy.minusDays(1))
                .fechaFin(hoy.plusDays(30)).prioridad(0).alcance("PRODUCTOS").productoIds(List.of(pan3.getId())).build()).getId();
        escalaId = escalaPrecioService.crear(EscalaPrecioRequest.builder().productoId(cafe3.getId()).cantidadMinima(12)
                .precioUnitario(new BigDecimal("2.00")).build()).getId();
        ComboResponse combo = comboService.crear(ComboRequest.builder().nombre("Desayuno RD03")
                .precio(new BigDecimal("2.40")).build());
        comboId = combo.getId();
        comboDetalleService.crear(ComboDetalleRequest.builder().comboId(comboId).productoId(cafe3.getId()).cantidad(1).build());
        comboDetalleService.crear(ComboDetalleRequest.builder().comboId(comboId).productoId(pan3.getId()).cantidad(2).build());

        ventaCombo = ventaService.registrarMostrador(canasta(pan3, 2, cafe3, 1), cajera.getId());
        ventaEscala = ventaService.registrarMostrador(canasta(cafe3, 12, null, 0), cajera.getId());
        ventaPromocion = ventaService.registrarMostrador(canasta(pan3, 3, null, 0), cajera.getId());
        pedido = ventaService.registrarPedido(canasta(pan3, 1, null, 0), cliente.getId());
    }

    private static RegistroVentaRequest canasta(ProductoResponse a, int cantidadA, ProductoResponse b, int cantidadB) {
        List<LineaVentaRequest> lineas = new ArrayList<>();
        lineas.add(LineaVentaRequest.builder().productoId(a.getId()).cantidad(cantidadA).build());
        if (b != null) {
            lineas.add(LineaVentaRequest.builder().productoId(b.getId()).cantidad(cantidadB).build());
        }
        return RegistroVentaRequest.builder().lineas(lineas).build();
    }

    @Test
    @DisplayName("RD-03: venta con combo — encabezado, líneas, regla traducida y total que cuadra con lo guardado")
    void ventaConCombo() throws Exception {
        ventas();
        JsonNode r = ver("/reportes/RD-03?numero=" + ventaCombo.getId());
        List<JsonNode> f = filas(r);

        assertEquals("Venta #" + ventaCombo.getId() + " · Venta de mostrador", textoDe(f.get(0), "concepto"));
        assertEquals("Estado: COMPLETADA", textoDe(f.get(1), "concepto"));
        assertTrue(textoDe(f.get(2), "concepto").matches("Fecha: \\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}"), textoDe(f.get(2), "concepto"));
        assertEquals("Cajero: Carla Cajera", textoDe(f.get(3), "concepto"));
        Caja caja = cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(principal.getId()).orElseThrow();
        assertEquals("Sucursal: Principal · Caja: " + caja.getNombre() + " (" + caja.getCodigo() + ")", textoDe(f.get(4), "concepto"));
        assertEquals("IVA guardado en la venta: tasa 13.00 %, incluido en el precio", textoDe(f.get(5), "concepto"));
        // 2 panes ($2.00) + 1 café ($2.50) = $4.50; el combo cuesta $2.40 (ahorro $2.10): total $2.40 con IVA incluido.
        assertEquals("Ventas gravadas: $2.12 · Ventas exentas: $0.00 · IVA: $0.28", textoDe(f.get(6), "concepto"));
        assertEquals("Subtotal: $4.50 · Descuento: $2.10 · Total guardado: $2.40", textoDe(f.get(7), "concepto"));
        assertEquals("Verificación: líneas $4.50 − descuento $2.10 = $2.40 → cuadra con el total guardado ($2.40)",
                textoDe(f.get(8), "concepto"));
        assertTrue(textoDe(f.get(9), "concepto").startsWith("Regla de descuento: de todas las reglas aplicables"), textoDe(f.get(9), "concepto"));
        assertEquals("  Combo «Desayuno RD03» (#" + comboId + ") → precio conjunto $2.40 por combo; el ahorro se reparte "
                + "entre sus productos (configuración actual)", textoDe(f.get(10), "concepto"));

        JsonNode pan = fila(f, "Pan RD03");
        assertEquals("Pan RD03 [RD03-PAN]", textoDe(pan, "concepto"));
        assertEquals(2, pan.get("cantidad").asInt());
        assertDinero("1.00", pan.get("precio"));
        assertDinero("2.00", pan.get("subtotal"));
        assertDinero("0.93", pan.get("descuento"));
        assertEquals("Combo «Desayuno RD03» (#" + comboId + ")", textoDe(pan, "regla"));
        assertDinero("1.07", pan.get("totalLinea"));
        JsonNode cafe = fila(f, "Café RD03");
        assertEquals(1, cafe.get("cantidad").asInt());
        assertDinero("2.50", cafe.get("precio"));
        assertDinero("1.17", cafe.get("descuento"));
        assertDinero("1.33", cafe.get("totalLinea"));

        // Los totales de las líneas cuadran con la venta guardada (subtotal, descuento y total).
        JsonNode t = r.get("totales");
        assertEquals(3, t.get("cantidad").asInt());
        assertDinero("4.50", t.get("subtotal"));
        assertDinero("2.10", t.get("descuento"));
        assertDinero("2.40", t.get("totalLinea"));
        Venta guardada = ventaRepository.findById(ventaCombo.getId()).orElseThrow();
        assertEquals(0, guardada.getSubtotal().compareTo(t.get("subtotal").decimalValue()));
        assertEquals(0, guardada.getDescuento().compareTo(t.get("descuento").decimalValue()));
        assertEquals(0, guardada.getTotal().compareTo(t.get("totalLinea").decimalValue()));
        assertEquals(0, guardada.getVentasGravadas().add(guardada.getVentasExentas()).add(guardada.getIva())
                .compareTo(guardada.getTotal()));
    }

    @Test
    @DisplayName("RD-03: mayoreo (\"Mayoreo desde 12 u\") y promoción (\"Promoción «X» (#id)\") se traducen a texto")
    void ventaConMayoreoYPromocion() throws Exception {
        ventas();

        List<JsonNode> e = filas(ver("/reportes/RD-03?numero=" + ventaEscala.getId()));
        JsonNode linea = fila(e, "Café RD03");
        assertEquals(12, linea.get("cantidad").asInt());
        assertDinero("30.00", linea.get("subtotal"));
        assertDinero("6.00", linea.get("descuento"));
        assertEquals("Mayoreo desde 12 u (#" + escalaId + ")", textoDe(linea, "regla"));
        assertDinero("24.00", linea.get("totalLinea"));
        assertTrue(e.stream().anyMatch(x -> textoDe(x, "concepto").equals("  Mayoreo desde 12 u (#" + escalaId
                + ") → desde 12 u cada unidad cuesta $2.00 (configuración actual)")), e.toString());

        List<JsonNode> p = filas(ver("/reportes/RD-03?numero=" + ventaPromocion.getId()));
        JsonNode pan = fila(p, "Pan RD03");
        assertDinero("3.00", pan.get("subtotal"));
        assertDinero("0.30", pan.get("descuento"));
        assertEquals("Promoción «Mañana de pan RD03» (#" + promocionId + ")", textoDe(pan, "regla"));
        assertDinero("2.70", pan.get("totalLinea"));
        assertEquals("Subtotal: $3.00 · Descuento: $0.30 · Total guardado: $2.70", textoDe(p.get(7), "concepto"));
        assertTrue(p.stream().anyMatch(x -> textoDe(x, "concepto").startsWith("  Promoción «Mañana de pan RD03» (#" + promocionId
                + ") → 10.00 % sobre el importe de la línea, vigente del ")), p.toString());
    }

    @Test
    @DisplayName("RD-03: un pedido en línea sin entregar se muestra como reserva y el cliente es quien lo pidió")
    void pedidoEnLinea() throws Exception {
        ventas();
        List<JsonNode> f = filas(ver("/reportes/RD-03?numero=" + pedido.getId()));
        assertEquals("Venta #" + pedido.getId() + " · Pedido en línea", textoDe(f.get(0), "concepto"));
        assertEquals("Estado: PENDIENTE (pedido sin entregar: es una reserva y todavía no cuenta como venta, DD-07)",
                textoDe(f.get(1), "concepto"));
        assertEquals("Cliente: Cris Cliente", textoDe(f.get(3), "concepto"));
        assertEquals("Sucursal: Principal", textoDe(f.get(4), "concepto"));
    }

    /** Ventas armadas a mano para los casos borde: IVA sumado al precio, total alterado, anulada con regla borrada y sin IVA. */
    private Venta ventaManual(String estado, boolean aplicaIva, boolean ivaIncluido, String gravadas, String exentas,
                              String iva, String subtotal, String descuento, String total, String reglaLinea) {
        Caja caja = cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(principal.getId()).orElseThrow();
        Venta venta = ventaRepository.saveAndFlush(Venta.builder().usuario(cajera).sucursal(principal).caja(caja)
                .tipo("MOSTRADOR").estado(estado).fecha(LocalDateTime.parse("2032-06-01T10:00:00"))
                .subtotal(new BigDecimal(subtotal)).descuento(new BigDecimal(descuento)).total(new BigDecimal(total))
                .aplicaIva(aplicaIva).ivaIncluido(ivaIncluido).tasaIvaAplicada(new BigDecimal("13.00"))
                .ventasGravadas(new BigDecimal(gravadas)).ventasExentas(new BigDecimal(exentas)).iva(new BigDecimal(iva)).build());
        Producto pan = productoRepository.findById(pan3.getId()).orElseThrow();
        Producto cafe = productoRepository.findById(cafe3.getId()).orElseThrow();
        ventaDetalleRepository.saveAndFlush(VentaDetalle.builder().venta(venta).producto(pan).cantidad(10)
                .precio(new BigDecimal("1.00")).descuento(BigDecimal.ZERO).subtotal(new BigDecimal("10.00"))
                .reglaAplicada(reglaLinea).build());
        ventaDetalleRepository.saveAndFlush(VentaDetalle.builder().venta(venta).producto(cafe).cantidad(1)
                .precio(new BigDecimal("2.00")).descuento(BigDecimal.ZERO).subtotal(new BigDecimal("2.00"))
                .exento(true).build());
        return venta;
    }

    @Test
    @DisplayName("RD-03: IVA no incluido (se suma), exento, venta anulada marcada (DD-01), regla que ya no existe y total que no cuadra")
    void ventasCasosBorde() throws Exception {
        ventas();

        // IVA sumado al precio: líneas 12.00 + IVA 1.30 = 13.30.
        Venta iva = ventaManual("COMPLETADA", true, false, "10.00", "2.00", "1.30", "12.00", "0.00", "13.30", null);
        List<JsonNode> f = filas(ver("/reportes/RD-03?numero=" + iva.getId()));
        assertEquals("IVA guardado en la venta: tasa 13.00 %, sumado al precio", textoDe(f.get(5), "concepto"));
        assertEquals("Ventas gravadas: $10.00 · Ventas exentas: $2.00 · IVA: $1.30", textoDe(f.get(6), "concepto"));
        assertEquals("Verificación: líneas $12.00 − descuento $0.00 = $12.00 + IVA $1.30 = $13.30 → cuadra con el total guardado ($13.30)",
                textoDe(f.get(8), "concepto"));
        assertEquals("Café RD03 [RD03-CAFE]", textoDe(fila(f, "Café RD03"), "concepto"));
        assertEquals("Exento", textoDe(fila(f, "Café RD03"), "iva"));
        assertEquals("Gravado", textoDe(fila(f, "Pan RD03"), "iva"));

        // Anulada: se muestra, marcada, y su regla borrada se dice sin romper el reporte.
        Venta anulada = ventaManual("ANULADA", true, true, "8.85", "2.00", "1.15", "12.00", "0.00", "12.00", "COMBO:99999");
        List<JsonNode> a = filas(ver("/reportes/RD-03?numero=" + anulada.getId()));
        assertEquals("Estado: ANULADA (marcada: conserva su fila por auditoría, DD-01, y no cuenta en las cifras de venta)",
                textoDe(a.get(1), "concepto"));
        assertEquals("Combo #99999 (ya no existe)", textoDe(fila(a, "Pan RD03"), "regla"));
        assertTrue(a.stream().anyMatch(x -> textoDe(x, "concepto").equals(
                "  Combo #99999 (ya no existe) → la regla ya no existe; el descuento se conserva como se guardó")), a.toString());

        // Total alterado en la base: el reporte lo dice con todas sus letras.
        Venta alterada = ventaManual("COMPLETADA", true, true, "8.85", "2.00", "1.15", "12.00", "0.00", "99.99", null);
        List<JsonNode> m = filas(ver("/reportes/RD-03?numero=" + alterada.getId()));
        assertEquals("Verificación: líneas $12.00 − descuento $0.00 = $12.00 → NO cuadra: la venta guardó $99.99",
                textoDe(m.get(8), "concepto"));

        // Sin IVA: todo es exento y el total es la suma de las líneas.
        Venta sinIva = ventaManual("COMPLETADA", false, true, "0.00", "12.00", "0.00", "12.00", "0.00", "12.00", null);
        List<JsonNode> s = filas(ver("/reportes/RD-03?numero=" + sinIva.getId()));
        assertEquals("IVA guardado en la venta: la venta no aplicó IVA", textoDe(s.get(5), "concepto"));
        assertEquals("Verificación: líneas $12.00 − descuento $0.00 = $12.00 → cuadra con el total guardado ($12.00)",
                textoDe(s.get(8), "concepto"));
    }

    @Test
    @DisplayName("RD-03: una cifra de RG-01 se rastrea hasta sus ventas: el total del día es la suma de los totales de RD-03 y el pedido sin entregar no cuenta")
    void cifraDeVentasSeRastreaHastaElDetalle() throws Exception {
        ventas();
        LocalDate hoy = LocalDate.now(reloj);
        JsonNode rg = ver("/reportes/RG-01?desde=" + hoy.minusDays(1) + "&hasta=" + hoy.plusDays(1));
        // 3 ventas de mostrador (combo $2.40, mayoreo $24.00, promoción $2.70); el pedido en línea PENDIENTE es reserva.
        assertEquals(3, rg.get("totales").get("ventas").asInt());
        assertDinero("29.10", rg.get("totales").get("total"));

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        for (VentaResponse venta : List.of(ventaCombo, ventaEscala, ventaPromocion)) {
            JsonNode detalle = ver("/reportes/RD-03?numero=" + venta.getId()).get("totales");
            total = total.add(detalle.get("totalLinea").decimalValue());
            descuento = descuento.add(detalle.get("descuento").decimalValue());
        }
        assertEquals(0, total.compareTo(rg.get("totales").get("total").decimalValue()));
        assertEquals(0, descuento.compareTo(rg.get("totales").get("descuentos").decimalValue()));
        assertDinero("8.40", rg.get("totales").get("descuentos")); // 2.10 + 6.00 + 0.30
        // y el pedido en línea sí tiene su detalle, aunque todavía no sea venta
        assertEquals("Estado: PENDIENTE (pedido sin entregar: es una reserva y todavía no cuenta como venta, DD-07)",
                textoDe(filas(ver("/reportes/RD-03?numero=" + pedido.getId())).get(1), "concepto"));
    }

    @Test
    @DisplayName("RD-03: la venta anulada sigue en la base y fuera de las cifras (DD-01), pero el detalle la muestra")
    void anuladaSigueVisible() throws Exception {
        ventas();
        Venta anulada = ventaManual("ANULADA", true, true, "8.85", "2.00", "1.15", "12.00", "0.00", "12.00", null);
        assertNotNull(ventaRepository.findById(anulada.getId()).orElse(null));
        // RG-01 no la cuenta ...
        JsonNode rg = ver("/reportes/RG-01?desde=2032-06-01&hasta=2032-06-01");
        assertEquals(0, rg.get("totales").get("ventas").asInt());
        // ... y RD-03 sí la muestra, con el mismo total que guardó.
        JsonNode r = ver("/reportes/RD-03?numero=" + anulada.getId());
        assertTrue(textoDe(filas(r).get(1), "concepto").startsWith("Estado: ANULADA"));
        assertDinero("12.00", r.get("totales").get("totalLinea"));
    }

    @Test
    @DisplayName("RD-03: la venta que no existe responde 404 y el número se valida")
    void ventaValidacion() throws Exception {
        mvc.perform(get("/reportes/RD-03?numero=99999999").with(como(Roles.ADMINISTRADOR))).andExpect(status().isNotFound());
        mvc.perform(get("/reportes/RD-03").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.numero").value("Número de venta o pedido es obligatorio."));
        mvc.perform(get("/reportes/RD-03?numero=-4").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.numero").value("Número de venta o pedido no puede ser menor que 1."));
    }

    @Test
    @DisplayName("RD-03: JSON, PDF y XLSX traen las mismas cifras (combo, mayoreo, IVA sumado y anulada)")
    void ventaSalidasConsistentes() throws Exception {
        ventas();
        Venta iva = ventaManual("COMPLETADA", true, false, "10.00", "2.00", "1.30", "12.00", "0.00", "13.30", null);
        Venta anulada = ventaManual("ANULADA", true, true, "8.85", "2.00", "1.15", "12.00", "0.00", "12.00", "COMBO:99999");
        consistencia("RD-03", "?numero=" + ventaCombo.getId(), "RD-03_detalle-venta_combo");
        consistencia("RD-03", "?numero=" + ventaEscala.getId(), "RD-03_detalle-venta_mayoreo");
        consistencia("RD-03", "?numero=" + iva.getId(), "RD-03_detalle-venta_iva-sumado");
        consistencia("RD-03", "?numero=" + anulada.getId(), "RD-03_detalle-venta_anulada");
    }

    // =====================================================================================================
    //  RD-04  Bitácora detallada de auditoría
    // =====================================================================================================

    private static final String LARGO = "x".repeat(2000);

    /**
     * <pre>
     *  L7  2032-02-29 23:59:59  Ana   AJUSTE_INVENTARIO  (fuera del rango de marzo)
     *  L1  2032-03-01 00:00:00  Ana   AJUSTE_INVENTARIO  10.500 -> 12.500
     *  L2  2032-03-05 10:15:30  Beto  CAMBIO_PRECIO      {"id":7,"precio":1.50} -> {"id":7,"precio":1.75}
     *  L3  2032-03-10 09:00:00  Ana   ANULACION_VENTA    {"estado":"COMPLETADA","total":4.5} -> {"estado":"ANULADA","total":4.5}
     *  L4  2032-03-20 16:45:00  Julia ACTUALIZACION_INFORMACION  (valor anterior de 2000+ caracteres) -> (nulo)
     *  L5  2032-03-31 23:59:59  Ana   LOGIN
     *  L6  2032-04-01 00:00:00  Ana   CAMBIO_ROL (fuera del rango de marzo)
     * </pre>
     */
    private void bitacora() {
        log("2032-02-29T23:59:59", admin, "AJUSTE_INVENTARIO", "ajuste manual (SALIDA) de Harina RD", "9.000", "8.000");
        log("2032-03-01T00:00:00", admin, "AJUSTE_INVENTARIO", "ajuste manual (ENTRADA) de Harina RD", "10.500", "12.500");
        log("2032-03-05T10:15:30", bodeguero, "CAMBIO_PRECIO", "se cambió el precio de Pan francés",
                "{\"id\":7,\"precio\":1.50}", "{\"id\":7,\"precio\":1.75}");
        log("2032-03-10T09:00:00", admin, "ANULACION_VENTA", "se anulo la venta 45",
                "{\"estado\":\"COMPLETADA\",\"total\":4.5}", "{\"estado\":\"ANULADA\",\"total\":4.5}");
        log("2032-03-20T16:45:00", jefe, "ACTUALIZACION_INFORMACION", "se actualizo una materia prima",
                "{\"id\":3,\"descripcion\":\"" + LARGO + "\"}", null);
        log("2032-03-31T23:59:59", admin, "LOGIN", "Inicio de sesión", null, null);
        log("2032-04-01T00:00:00", admin, "CAMBIO_ROL", "se cambió el rol de un usuario", "\"CAJERO\"", "\"ADMINISTRADOR\"");
    }

    private void log(String fecha, Usuario usuario, String operacion, String mensaje, String anterior, String posterior) {
        Evento evento = eventoRepository.findFirstByTituloOrderByIdAsc(operacion)
                .orElseGet(() -> eventoRepository.save(Evento.builder().titulo(operacion).descripcion(operacion).estado(true).build()));
        logRepository.saveAndFlush(Log.builder().evento(evento).usuario(usuario).mensaje(mensaje)
                .valorAnterior(anterior).valor(posterior).fecha(LocalDateTime.parse(fecha)).build());
    }

    private static final String MARZO = "desde=2032-03-01&hasta=2032-03-31";

    @Test
    @DisplayName("RD-04: cada registro del rango con quién, cuándo, la operación y los valores anterior y posterior (cifras exactas)")
    void bitacoraCifrasExactas() throws Exception {
        bitacora();
        JsonNode r = ver("/reportes/RD-04?" + MARZO);
        List<JsonNode> f = filas(r);

        // El 29/02 y el 01/04 (00:00:00) quedan fuera; el 01/03 00:00:00 y el 31/03 23:59:59 entran. Lo más reciente primero.
        assertEquals(5, f.size());
        assertEquals("2032-03-31T23:59:59", textoDe(f.get(0), "fecha"));
        assertEquals("Ana Auditora (#" + admin.getId() + ")", textoDe(f.get(0), "usuario"));
        assertEquals("ADMINISTRADOR", textoDe(f.get(0), "rol"));
        assertEquals("LOGIN", textoDe(f.get(0), "operacion"));
        assertEquals("Inicio de sesión", textoDe(f.get(0), "entidad"));
        assertNull(textoDe(f.get(0), "registroId"));
        assertEquals("—", textoDe(f.get(0), "valorAnterior"));
        assertEquals("—", textoDe(f.get(0), "valorPosterior"));

        assertEquals("ACTUALIZACION_INFORMACION", textoDe(f.get(1), "operacion"));
        assertEquals("Julia Jefa (#" + jefe.getId() + ")", textoDe(f.get(1), "usuario"));
        assertEquals(3, f.get(1).get("registroId").asInt());
        assertEquals("id: 3; descripcion: " + LARGO, textoDe(f.get(1), "valorAnterior")); // completo en pantalla
        assertEquals("—", textoDe(f.get(1), "valorPosterior"));

        assertEquals("ANULACION_VENTA", textoDe(f.get(2), "operacion"));
        assertEquals("se anulo la venta 45", textoDe(f.get(2), "entidad"));
        assertEquals("estado: COMPLETADA; total: 4.5", textoDe(f.get(2), "valorAnterior"));
        assertEquals("estado: ANULADA; total: 4.5", textoDe(f.get(2), "valorPosterior"));

        assertEquals("CAMBIO_PRECIO", textoDe(f.get(3), "operacion"));
        assertEquals("Beto Bodega (#" + bodeguero.getId() + ")", textoDe(f.get(3), "usuario"));
        assertEquals(7, f.get(3).get("registroId").asInt());
        assertEquals("id: 7; precio: 1.5", textoDe(f.get(3), "valorAnterior"));
        assertEquals("id: 7; precio: 1.75", textoDe(f.get(3), "valorPosterior"));

        assertEquals("2032-03-01T00:00:00", textoDe(f.get(4), "fecha"));
        assertEquals("10.5", textoDe(f.get(4), "valorAnterior"));
        assertEquals("12.5", textoDe(f.get(4), "valorPosterior"));

        assertEquals("5 registros", textoDe(r.get("totales"), "usuario"));
    }

    @Test
    @DisplayName("RD-04: filtra por usuario, por tipo de operación y por ambos; un filtro sin resultados da cero registros")
    void bitacoraFiltros() throws Exception {
        bitacora();

        List<JsonNode> deAna = filas(ver("/reportes/RD-04?" + MARZO + "&usuarioId=" + admin.getId()));
        assertEquals(3, deAna.size());
        for (JsonNode x : deAna) {
            assertTrue(textoDe(x, "usuario").startsWith("Ana Auditora"));
        }

        List<JsonNode> precios = filas(ver("/reportes/RD-04?" + MARZO + "&operacion=CAMBIO_PRECIO"));
        assertEquals(1, precios.size());
        assertEquals("se cambió el precio de Pan francés", textoDe(precios.get(0), "entidad"));

        assertEquals(1, filas(ver("/reportes/RD-04?" + MARZO + "&usuarioId=" + admin.getId() + "&operacion=AJUSTE_INVENTARIO")).size());
        JsonNode ninguno = ver("/reportes/RD-04?" + MARZO + "&usuarioId=" + bodeguero.getId() + "&operacion=LOGIN");
        assertEquals(0, ninguno.get("filas").size());
        assertEquals("0 registros", textoDe(ninguno.get("totales"), "usuario"));

        // Un solo día
        assertEquals(1, filas(ver("/reportes/RD-04?desde=2032-03-10&hasta=2032-03-10")).size());
        // Sin parámetros usa el mes en curso: no trae los de 2032
        JsonNode porDefecto = ver("/reportes/RD-04");
        assertEquals("Todos", porDefecto.get("metadatos").get("parametros").get(0).get("valor").asText());
        assertEquals("Todos", porDefecto.get("metadatos").get("parametros").get(1).get("valor").asText());
    }

    @Test
    @DisplayName("RD-04: cuadra registro por registro con la pantalla de bitácora (/logs): mismos registros, mismo orden, mismos valores")
    void bitacoraCuadraConLaPantalla() throws Exception {
        bitacora();
        JsonNode pantalla = ver("/logs?fechaDesde=2032-03-01&fechaHasta=2032-03-31&init=0&page=500");
        List<JsonNode> reporte = filas(ver("/reportes/RD-04?" + MARZO));

        assertEquals(pantalla.size(), reporte.size());
        for (int i = 0; i < pantalla.size(); i++) {
            JsonNode log = pantalla.get(i);
            JsonNode fila = reporte.get(i);
            assertEquals(log.get("fecha").asText().substring(0, 19), textoDe(fila, "fecha"));
            assertEquals(log.get("eventoTitulo").asText(), textoDe(fila, "operacion"));
            assertEquals(log.get("mensaje").asText(), textoDe(fila, "entidad"));
            assertTrue(textoDe(fila, "usuario").endsWith("(#" + log.get("usuarioId").asInt() + ")"));
            assertEquals(TextoBitacora.formatear(textoDe(log, "valorAnterior")), textoDe(fila, "valorAnterior"));
            assertEquals(TextoBitacora.formatear(textoDe(log, "valorPosterior")), textoDe(fila, "valorPosterior"));
        }
    }

    @Test
    @DisplayName("RD-04: el catálogo ofrece solo los usuarios con bitácora y los tipos de operación reales")
    void bitacoraContrato() throws Exception {
        bitacora();
        JsonNode rd04 = null;
        for (JsonNode d : ver("/reportes")) {
            if ("RD-04".equals(d.get("codigo").asText())) {
                rd04 = d;
            }
        }
        assertNotNull(rd04);
        assertEquals("usuarioId", rd04.get("parametros").get(0).get("clave").asText());
        assertEquals("operacion", rd04.get("parametros").get(1).get("clave").asText());
        List<String> usuarios = new ArrayList<>();
        rd04.get("parametros").get(0).get("opciones").forEach(o -> usuarios.add(o.get("etiqueta").asText()));
        assertTrue(usuarios.contains("Ana Auditora (ADMINISTRADOR)"), usuarios.toString());
        assertTrue(usuarios.contains("Julia Jefa (JEFE_PRODUCCION)"), usuarios.toString());
        assertFalse(usuarios.stream().anyMatch(u -> u.startsWith("Carla Cajera")), "Carla no tiene registros en la bitácora");
        List<String> operaciones = new ArrayList<>();
        rd04.get("parametros").get(1).get("opciones").forEach(o -> operaciones.add(o.get("valor").asText()));
        assertTrue(operaciones.containsAll(List.of("AJUSTE_INVENTARIO", "CAMBIO_PRECIO", "ANULACION_VENTA", "LOGIN")), operaciones.toString());

        mvc.perform(get("/reportes/RD-04?" + MARZO + "&usuarioId=999999").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.usuarioId").value(org.hamcrest.Matchers.containsString("no es válida")));
        mvc.perform(get("/reportes/RD-04?" + MARZO + "&operacion=BORRAR_TODO").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.operacion").value(org.hamcrest.Matchers.containsString("no es válida")));
    }

    @Test
    @DisplayName("RD-04: JSON, PDF y XLSX traen las mismas cifras; los valores largos se recortan con «…» solo en el PDF")
    void bitacoraSalidas() throws Exception {
        bitacora();
        String consulta = "?" + MARZO;

        MvcResult pdfRespuesta = mvc.perform(get("/reportes/RD-04/pdf" + consulta).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        MvcResult xlsxRespuesta = mvc.perform(get("/reportes/RD-04/xlsx" + consulta).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        byte[] pdf = pdfRespuesta.getResponse().getContentAsByteArray();
        byte[] xlsx = xlsxRespuesta.getResponse().getContentAsByteArray();
        guardarMuestra("RD-04_bitacora-auditoria.pdf", pdf);
        guardarMuestra("RD-04_bitacora-auditoria.xlsx", xlsx);

        String textoPdf = textoPdf(pdf).replaceAll("\\s+", " ");
        // El valor largo NO aparece completo en el PDF: se recorta con «…» a 320 caracteres.
        assertFalse(textoPdf.contains(LARGO.substring(0, 400)));
        assertTrue(textoPdf.contains("…"), "El PDF recorta con …");
        // 320 caracteres menos el «…» y los 20 de «id: 3; descripcion: » = 299 equis visibles (de las 2000 guardadas)
        assertEquals(Rd04BitacoraDetallada.MAX_CARACTERES_PDF - 1 - "id: 3; descripcion: ".length(),
                textoPdf.chars().filter(c -> c == 'x').count());
        // En el XLSX el texto sigue completo, igual que en pantalla.
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet hoja = libro.getSheetAt(0);
            int encabezado = hoja.getPaneInformation().getHorizontalSplitPosition() - 1;
            assertEquals("Fecha y hora", hoja.getRow(encabezado).getCell(0).getStringCellValue());
            assertEquals("id: 3; descripcion: " + LARGO, hoja.getRow(encabezado + 2).getCell(6).getStringCellValue());
        }
        // El resto del PDF sí trae todo: operación, usuario y los valores cortos.
        assertTrue(textoPdf.contains("RD-04 · Bitácora detallada de auditoría"), textoPdf);
        assertTrue(textoPdf.contains("estado: COMPLETADA; total: 4.5"), textoPdf);
        assertTrue(textoPdf.contains("id: 7; precio: 1.75"), textoPdf);

        consistencia("RD-04", consulta, "RD-04_bitacora-auditoria");
    }

    // =====================================================================================================
    //  V28: relleno del usuario en los movimientos anteriores
    // =====================================================================================================

    @Autowired private javax.sql.DataSource dataSource;

    @Test
    @DisplayName("V28: el relleno devuelve el usuario a movimientos antiguos desde la bitácora real, el ajuste y el traslado; no confunde los de producto")
    void migracionRellenaElUsuario() throws Exception {
        MateriaPrimaResponse sal = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre("Sal RD28")
                .descripcion("Sal fina").unidadMedida("kg").precio(BigDecimal.ONE).build());

        // Tres movimientos hechos por el servicio real: dejan su registro en la bitácora con el JSON de verdad.
        autenticar(bodeguero);
        var entrada = movimientoService.crear(MovimientoInventarioRequest.builder().materiaPrimaId(sal.getId())
                .tipo("ENTRADA").cantidad(new BigDecimal("30")).costoInicial(new BigDecimal("0.500"))
                .documento("FAC-28").motivo("Compra #28 a Salinas RD").build());
        autenticar(jefe);
        movimientoService.registrarAjuste(MovimientoInventarioRequest.builder().materiaPrimaId(sal.getId())
                .tipo("SALIDA").cantidad(new BigDecimal("2")).motivo("Ajuste: bolsa rota").build());
        var ajuste = movimientoRepository.findAll().stream()
                .filter(m -> m.getInventario().getMateriaPrima().getId().equals(sal.getId())
                        && "SALIDA".equals(m.getTipo())).findFirst().orElseThrow();

        // Un traslado con su usuario, y un movimiento de otro insumo con el mismo id que un movimiento de PRODUCTO.
        InventarioMateriaPrima inventario = ajuste.getInventario();
        jdbc.update("INSERT INTO traslados (documento, sucursal_origen_id, sucursal_destino_id, fecha, usuario_id) "
                + "VALUES ('TRA-RD28', ?, ?, '2032-01-01', ?)", principal.getId(), norte.getId(), cajera.getId());
        SecurityContextHolder.clearContext();
        var traslado = movimientoRepository.saveAndFlush(MovimientoInventario.builder().inventario(inventario)
                .sucursal(principal).tipo("SALIDA").cantidad(BigDecimal.ONE).documento("TRA-RD28")
                .motivo("Traslado TRA-RD28 hacia Norte RD").build());
        var huerfano = movimientoRepository.saveAndFlush(MovimientoInventario.builder().inventario(inventario)
                .sucursal(principal).tipo("SALIDA").cantidad(BigDecimal.ONE).motivo("Sin rastro en la bitácora").build());
        Evento registro = eventoRepository.findFirstByTituloOrderByIdAsc("REGISTRO_INFORMACION").orElseThrow();
        logRepository.saveAndFlush(Log.builder().evento(registro).usuario(cliente)
                .mensaje("se ha hecho SALIDA para Pan de otro inventario")
                .valor("{\"id\":" + huerfano.getId() + ",\"inventarioId\":1,\"productoId\":5,\"producto\":\"Pan\"}").build());

        // Estado de antes de V28: ningún movimiento conocía a su usuario. El huérfano es de hace una hora: ningún
        // registro de la bitácora cae cerca de su hora.
        entityManager.flush();
        jdbc.update("UPDATE movimientos_inventario SET usuario_id = NULL");
        jdbc.update("UPDATE movimientos_inventario SET fecha = fecha - interval '1 hour' WHERE id = ?", huerfano.getId());
        entityManager.clear();

        ejecutarV28();

        assertEquals(bodeguero.getId(), usuarioDelMovimiento(entrada.getId()), "entrada: de la bitácora (REGISTRO_INFORMACION)");
        assertEquals(jefe.getId(), usuarioDelMovimiento(ajuste.getId()), "ajuste: de la bitácora (AJUSTE_INVENTARIO)");
        assertEquals(cajera.getId(), usuarioDelMovimiento(traslado.getId()), "traslado: del usuario del traslado");
        assertNull(usuarioDelMovimiento(huerfano.getId()), "un registro de PRODUCTO con el mismo id no es de este insumo");

        // Idempotente: correrla otra vez no cambia nada ni falla (en producción el esquema lo creó Hibernate).
        ejecutarV28();
        assertEquals(bodeguero.getId(), usuarioDelMovimiento(entrada.getId()));
    }

    /** Corre el script de la migración tal cual está en el proyecto, dentro de la transacción de la prueba. */
    private void ejecutarV28() {
        var conexion = org.springframework.jdbc.datasource.DataSourceUtils.getConnection(dataSource);
        try {
            org.springframework.jdbc.datasource.init.ScriptUtils.executeSqlScript(conexion,
                    new org.springframework.core.io.support.EncodedResource(
                            new org.springframework.core.io.ClassPathResource("db/migration/V28__hu48_usuario_en_movimientos.sql"), "UTF-8"));
        } finally {
            org.springframework.jdbc.datasource.DataSourceUtils.releaseConnection(conexion, dataSource);
        }
    }

    private Integer usuarioDelMovimiento(Integer movimientoId) {
        return jdbc.queryForObject("SELECT usuario_id FROM movimientos_inventario WHERE id = ?", Integer.class, movimientoId);
    }

    // =====================================================================================================
    //  Autorización por contrato
    // =====================================================================================================

    private static final Map<String, List<String>> PERMITIDOS = Map.of(
            "RD-01", List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO),
            "RD-02", List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION),
            "RD-03", List.of(Roles.ADMINISTRADOR),
            "RD-04", List.of(Roles.ADMINISTRADOR));

    @Test
    @DisplayName("autorización: 200 con el rol permitido y 403 con cualquier otro, en pantalla, PDF y XLSX; el catálogo no ofrece lo prohibido")
    void autorizacion() throws Exception {
        kardex();
        produccion();
        ventas();
        bitacora();

        Map<String, String> consultas = Map.of(
                "RD-01", "?materiaPrimaId=" + harina.getId() + "&desde=2032-01-01&hasta=2032-01-31",
                "RD-02", "?numero=" + terminada.getId(),
                "RD-03", "?numero=" + ventaCombo.getId(),
                "RD-04", "?" + MARZO);
        List<String> roles = List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO, Roles.DESPACHADOR,
                Roles.CAJERO, Roles.CLIENTE);
        entityManager.flush();

        for (String codigo : List.of("RD-01", "RD-02", "RD-03", "RD-04")) {
            for (String rol : roles) {
                boolean permitido = PERMITIDOS.get(codigo).contains(rol);
                for (String salida : List.of("", "/pdf", "/xlsx")) {
                    mvc.perform(get("/reportes/" + codigo + salida + consultas.get(codigo)).with(como(rol)))
                            .andExpect(permitido ? status().isOk() : status().isForbidden());
                }
                if (List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO, Roles.DESPACHADOR).contains(rol)) {
                    // El catálogo solo ofrece lo que el rol puede generar.
                    JsonNode catalogo = ver(rol, "/reportes");
                    boolean ofrecido = false;
                    for (JsonNode d : catalogo) {
                        ofrecido |= d.get("codigo").asText().equals(codigo);
                    }
                    assertEquals(permitido, ofrecido, codigo + " para " + rol);
                }
            }
            TestSecurityContextHolder.clearContext(); // sin sesión: ni siquiera la que dejó el arranque de la prueba
            mvc.perform(get("/reportes/" + codigo + consultas.get(codigo))).andExpect(status().isUnauthorized());
        }
    }

    // =====================================================================================================
    //  Consistencia JSON = PDF = XLSX
    // =====================================================================================================

    /** Genera las tres salidas con los mismos parámetros y compara celda por celda; guarda las muestras. */
    private void consistencia(String codigo, String consulta, String nombreMuestra) throws Exception {
        entityManager.flush();

        JsonNode pantalla = json.readTree(mvc.perform(get("/reportes/" + codigo + consulta + "&size=500")
                        .with(como(Roles.ADMINISTRADOR))).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString());
        MvcResult pdfRespuesta = mvc.perform(get("/reportes/" + codigo + "/pdf" + consulta).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        MvcResult xlsxRespuesta = mvc.perform(get("/reportes/" + codigo + "/xlsx" + consulta).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();

        assertTrue(pdfRespuesta.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION).startsWith("attachment; filename=\"" + codigo + "_"));
        assertEquals("application/pdf", pdfRespuesta.getResponse().getContentType());
        byte[] pdf = pdfRespuesta.getResponse().getContentAsByteArray();
        byte[] xlsx = xlsxRespuesta.getResponse().getContentAsByteArray();
        guardarMuestra(nombreMuestra + ".pdf", pdf);
        guardarMuestra(nombreMuestra + ".xlsx", xlsx);

        List<JsonNode> columnas = new ArrayList<>();
        pantalla.get("columnas").forEach(columnas::add);
        List<JsonNode> filas = filas(pantalla);
        JsonNode totales = pantalla.get("totales");

        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet hoja = libro.getSheetAt(0);
            int encabezado = hoja.getPaneInformation().getHorizontalSplitPosition() - 1;
            for (int c = 0; c < columnas.size(); c++) {
                assertEquals(columnas.get(c).get("titulo").asText(), hoja.getRow(encabezado).getCell(c).getStringCellValue());
            }
            for (int i = 0; i < filas.size(); i++) {
                compararFilaXlsx(hoja.getRow(encabezado + 1 + i), columnas, filas.get(i));
            }
            int siguiente = encabezado + 1 + filas.size();
            if (totales != null && !totales.isNull()) {
                compararFilaXlsx(hoja.getRow(siguiente), columnas, totales);
                siguiente++;
            }
            assertEquals(siguiente, hoja.getLastRowNum() + 1, "el XLSX no trae filas de más");
        }

        String textoPdf = textoPdf(pdf).replaceAll("\\s+", " ");
        assertTrue(textoPdf.contains("Panadería SigPan") || textoPdf.contains("SIGPAN") || textoPdf.contains(codigo), textoPdf);
        assertTrue(textoPdf.contains("Ana Auditora"), "Generado por: " + textoPdf);
        List<JsonNode> todas = new ArrayList<>(filas);
        if (totales != null && !totales.isNull()) {
            todas.add(totales);
        }
        for (JsonNode fila : todas) {
            for (JsonNode columna : columnas) {
                JsonNode valor = fila.get(columna.get("clave").asText());
                if (valor == null || valor.isNull()) {
                    continue;
                }
                TipoColumna tipo = TipoColumna.valueOf(columna.get("tipo").asText());
                String esperado = textoDelPdf(tipo, valor, codigo, columna.get("clave").asText());
                assertTrue(textoPdf.contains(esperado),
                        "Falta en el PDF «" + esperado + "» (" + columna.get("clave").asText() + ")\n" + textoPdf);
            }
        }
    }

    /** Texto con el que el PDF escribe un valor; los textos largos se comprueban por su comienzo (puede partirse en líneas). */
    private static String textoDelPdf(TipoColumna tipo, JsonNode valor, String codigo, String clave) {
        Object objeto = switch (tipo) {
            // Un texto puede partirse en varias líneas dentro de su celda: se comprueba su primera palabra
            // (el texto completo se compara exacto en el XLSX y, en los casos clave, en las pruebas de cada reporte).
            case TEXTO -> {
                String palabra = valor.asText().trim().split("\\s+")[0];
                yield palabra.length() > 8 ? palabra.substring(0, 8) : palabra;
            }
            case ENTERO -> valor.asLong();
            case FECHA_HORA -> LocalDateTime.parse(valor.asText());
            case FECHA -> LocalDate.parse(valor.asText().substring(0, 10));
            default -> valor.decimalValue();
        };
        return FormateadorValores.formatear(tipo, objeto);
    }

    private static void compararFilaXlsx(Row fila, List<JsonNode> columnas, JsonNode esperada) {
        assertNotNull(fila, "falta una fila en el XLSX");
        for (int i = 0; i < columnas.size(); i++) {
            String clave = columnas.get(i).get("clave").asText();
            TipoColumna tipo = TipoColumna.valueOf(columnas.get(i).get("tipo").asText());
            JsonNode valor = esperada.get(clave);
            Cell celda = fila.getCell(i);
            if (valor == null || valor.isNull()) {
                assertTrue(celda == null || celda.getCellType() == CellType.BLANK, clave + " debería estar vacía");
                continue;
            }
            switch (tipo) {
                case TEXTO -> assertEquals(valor.asText(), celda.getStringCellValue(), clave);
                case ENTERO -> assertEquals(valor.asLong(), (long) celda.getNumericCellValue(), clave);
                case FECHA_HORA -> assertEquals(LocalDateTime.parse(valor.asText()), celda.getLocalDateTimeCellValue(), clave);
                case FECHA -> assertEquals(LocalDate.parse(valor.asText().substring(0, 10)),
                        celda.getLocalDateTimeCellValue().toLocalDate(), clave);
                default -> assertEquals(0, valor.decimalValue().setScale(3, RoundingMode.HALF_UP).compareTo(
                                BigDecimal.valueOf(celda.getNumericCellValue()).setScale(3, RoundingMode.HALF_UP)),
                        clave + ": " + valor + " vs " + celda.getNumericCellValue());
            }
        }
    }

    private static String textoPdf(byte[] pdf) throws Exception {
        try (PDDocument documento = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(documento).replace(' ', ' ');
        }
    }

    private static void guardarMuestra(String nombre, byte[] contenido) throws Exception {
        Files.createDirectories(MUESTRAS);
        Files.write(MUESTRAS.resolve(nombre), contenido);
    }
}
