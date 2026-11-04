package ues.edu.sv.panaderia.reportes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.MovimientoProducto;
import ues.edu.sv.panaderia.modelo.entity.Produccion;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;
import ues.edu.sv.panaderia.repository.MovimientoProductoRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Reportes sumarizados (RS-01 a RS-04) contra PostgreSQL real con un conjunto de datos conocido (2031, para no
 * chocar con nada). Todas las cifras de los reportes de ventas son SIN IVA, y el IVA de la prueba (13 % incluido)
 * se escogio para que cada linea se divida exacta.
 *
 * <pre>
 *  venta  fecha (local)         suc  tipo       estado     lineas (cantidad, bruto, descuento, regla, costo unit.)
 *  V1     2031-02-10 10:00      PRI  MOSTRADOR  COMPLETADA Pan 100, 113.00                         c 0.60   (mes previo)
 *  V2     2031-03-02 10:00      PRI  MOSTRADOR  COMPLETADA Pan 200, 226.00; Concha 50, 113.00      c 0.60 / 1.50
 *  V3     2031-03-31 23:30      PRI  MOSTRADOR  COMPLETADA Pan 50, 56.50          (ultima hora de marzo, hora local)
 *  V4     2031-04-01 00:15      PRI  MOSTRADOR  COMPLETADA Pan 10, 11.30          (primera hora de abril)
 *  V5     2031-03-05 12:00      PRI  EN_LINEA   ENTREGADO  Concha 25, 56.50; Gaseosa 20, 20.00 exenta   c 1.50 / 1.20
 *  V6-V10 canceladas, anuladas y pedidos sin entregar (no cuentan)
 *  V11    2031-03-10 11:00      NOR  MOSTRADOR  COMPLETADA Pan 100, 113.00, desc 11.30 PROMOCION:1
 *  V12    2031-03-12 09:00      PRI  MOSTRADOR  COMPLETADA Concha 20, 45.20, desc 9.04 COMBO:2; Gaseosa 10, 10.00 exenta, desc 2.00 COMBO:2
 *  V13    2031-03-15 16:00      PRI  EN_LINEA   ENTREGADO  Pan 300, 339.00, desc 33.90 ESCALA:3
 *  V14    2031-04-15 12:00      PRI  EN_LINEA   ENTREGADO  Concha 10, 22.60
 *  V15    2031-04-20 08:00      PRI  MOSTRADOR  COMPLETADA Pan 10, 11.30, desc 1.13 (sin regla guardada)
 *  V16    2031-04-25 10:00      PRI  MOSTRADOR  COMPLETADA Galleta 10, 11.30 (la linea no guardo su costo: se usa el ultimo conocido, 0.80)
 *  V17    2031-04-26 10:00      PRI  MOSTRADOR  COMPLETADA Sin costo 5, 5.65, costo unitario 0
 * </pre>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportesSumarizadosIntegracionTest {

    private static final String DESDE = "2031-03-01";
    private static final String HASTA = "2031-04-30";
    private static final Path MUESTRAS = Path.of("D:/sigpan-wt/n-rs/muestras");

    private static final String RS01 = "/reportes/RS-01?desde=" + DESDE + "&hasta=" + HASTA;
    private static final String RS02 = "/reportes/RS-02?desde=2031-03-01&hasta=2031-03-31";
    private static final String RS03 = "/reportes/RS-03?desde=" + DESDE + "&hasta=" + HASTA;
    private static final String RS04 = "/reportes/RS-04?desde=" + DESDE + "&hasta=" + HASTA;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private VentaRepository ventaRepository;
    @Autowired
    private VentaDetalleRepository ventaDetalleRepository;
    @Autowired
    private SucursalRepository sucursalRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RolRepository rolRepository;
    @Autowired
    private CategoriaRepository categoriaRepository;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private MateriaPrimaRepository materiaPrimaRepository;
    @Autowired
    private InventarioMateriaPrimaRepository inventarioMateriaRepository;
    @Autowired
    private InventarioProductoRepository inventarioProductoRepository;
    @Autowired
    private MovimientoInventarioRepository movimientoInventarioRepository;
    @Autowired
    private MovimientoProductoRepository movimientoProductoRepository;
    @Autowired
    private FormulaRepository formulaRepository;
    @Autowired
    private ProduccionRepository produccionRepository;

    private Usuario gerente;
    private Sucursal principal;
    private Sucursal norte;
    private Producto pan;
    private Producto concha;
    private Producto gaseosa;
    private Producto galleta;
    private Producto sinCosto;

    /** Una linea de venta: cantidad, importe bruto, descuento, regla, costo unitario guardado y si era exenta. */
    private record L(Producto producto, int cantidad, String bruto, String descuento, String regla, String costo,
                     boolean exenta) {
        static L de(Producto p, int cantidad, String bruto, String costo) {
            return new L(p, cantidad, bruto, "0.00", null, costo, false);
        }

        L con(String descuento, String regla) {
            return new L(producto, cantidad, bruto, descuento, regla, costo, exenta);
        }
    }

    @BeforeEach
    void datos() {
        Rol rol = rolRepository.findByNombre(Roles.ADMINISTRADOR)
                .orElseGet(() -> rolRepository.save(Rol.builder().nombre(Roles.ADMINISTRADOR).build()));
        gerente = usuarioRepository.save(Usuario.builder().nombre("Ana María Gerente")
                .email("ana.gerente@sumarizados.test").password("x").rol(rol).build());
        principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();
        norte = sucursalRepository.save(Sucursal.builder().nombre("Norte").codigo("NOR").build());

        Categoria panes = categoriaRepository.save(Categoria.builder().nombre("Panes IT").build());
        Categoria dulces = categoriaRepository.save(Categoria.builder().nombre("Dulces IT").build());
        Categoria bebidas = categoriaRepository.save(Categoria.builder().nombre("Bebidas IT").build());

        pan = producto("it-pan", "Pan francés IT", panes, "1.13", TipoProducto.ELABORADO, Especialidad.PAN_FRANCES);
        concha = producto("it-concha", "Concha IT", dulces, "2.26", TipoProducto.ELABORADO, Especialidad.PAN_DULCE);
        gaseosa = producto("it-gaseosa", "Gaseosa IT", bebidas, "1.00", TipoProducto.REVENTA, Especialidad.BOCADILLOS);
        galleta = producto("it-galleta", "Galleta IT", dulces, "1.13", TipoProducto.REVENTA, Especialidad.BOCADILLOS);
        sinCosto = producto("it-sincosto", "Sin costo IT", dulces, "1.13", TipoProducto.REVENTA, Especialidad.BOCADILLOS);

        // Ultimo costo conocido de la galleta (lo usa la linea que no guardo el suyo).
        movimientoProducto(inventarioProducto(galleta, principal), "ENTRADA", "100", "2031-02-01T08:00",
                "Compra", "CCF-1", "0.80");
        movimientoProducto(inventarioProducto(galleta, principal), "SALIDA", "100", "2031-02-01T09:00",
                "Ajuste de salida", null, "0.80");

        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-02-10T10:00", L.de(pan, 100, "113.00", "0.60"));
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-03-02T10:00",
                L.de(pan, 200, "226.00", "0.60"), L.de(concha, 50, "113.00", "1.50"));
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-03-31T23:30", L.de(pan, 50, "56.50", "0.60"));
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-04-01T00:15", L.de(pan, 10, "11.30", "0.60"));
        venta(principal, "EN_LINEA", "ENTREGADO", "2031-03-05T12:00",
                L.de(concha, 25, "56.50", "1.50"), exenta(gaseosa, 20, "20.00", "0.00", null, "1.20"));

        // No cuentan: canceladas, anuladas (DD-01) y pedidos en linea sin entregar (DD-07).
        venta(principal, "MOSTRADOR", "CANCELADO", "2031-03-06T10:00", L.de(pan, 1000, "1130.00", "0.60"));
        venta(principal, "MOSTRADOR", "ANULADA", "2031-03-07T10:00", L.de(pan, 1000, "1130.00", "0.60"));
        venta(principal, "EN_LINEA", "PENDIENTE", "2031-03-08T10:00", L.de(pan, 1000, "1130.00", "0.60"));
        venta(principal, "EN_LINEA", "LISTO", "2031-03-09T10:00", L.de(pan, 1000, "1130.00", "0.60"));
        venta(principal, "EN_LINEA", "CANCELADO", "2031-03-09T11:00", L.de(pan, 1000, "1130.00", "0.60"));

        venta(norte, "MOSTRADOR", "COMPLETADA", "2031-03-10T11:00",
                L.de(pan, 100, "113.00", "0.60").con("11.30", "PROMOCION:1"));
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-03-12T09:00",
                L.de(concha, 20, "45.20", "1.50").con("9.04", "COMBO:2"),
                exenta(gaseosa, 10, "10.00", "2.00", "COMBO:2", "1.20"));
        venta(principal, "EN_LINEA", "ENTREGADO", "2031-03-15T16:00",
                L.de(pan, 300, "339.00", "0.60").con("33.90", "ESCALA:3"));
        venta(principal, "EN_LINEA", "ENTREGADO", "2031-04-15T12:00", L.de(concha, 10, "22.60", "1.50"));
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-04-20T08:00",
                L.de(pan, 10, "11.30", "0.60").con("1.13", null));
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-04-25T10:00", L.de(galleta, 10, "11.30", null));
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-04-26T10:00", L.de(sinCosto, 5, "5.65", "0.00"));
    }

    // ---------------------------------------------------------------- datos de apoyo

    private Producto producto(String codigo, String nombre, Categoria categoria, String precio, TipoProducto tipo,
                              Especialidad especialidad) {
        return productoRepository.save(Producto.builder().codigo(codigo).nombre(nombre).categoria(categoria)
                .precio(new BigDecimal(precio)).stockMinimo(0).unidadVenta("unidad").especialidad(especialidad)
                .tipo(tipo).build());
    }

    private static L exenta(Producto producto, int cantidad, String bruto, String descuento, String regla, String costo) {
        return new L(producto, cantidad, bruto, descuento, regla, costo, true);
    }

    /** Guarda la venta con el desglose de IVA que le correspondia (13 % incluido en el precio) y sus lineas. */
    private void venta(Sucursal sucursal, String tipo, String estado, String fecha, L... lineas) {

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        BigDecimal gravado = BigDecimal.ZERO;
        BigDecimal exento = BigDecimal.ZERO;
        for (L l : lineas) {
            BigDecimal bruto = new BigDecimal(l.bruto());
            BigDecimal desc = new BigDecimal(l.descuento());
            subtotal = subtotal.add(bruto);
            descuento = descuento.add(desc);
            if (l.exenta()) {
                exento = exento.add(bruto.subtract(desc));
            } else {
                gravado = gravado.add(bruto.subtract(desc));
            }
        }
        BigDecimal gravadas = gravado.divide(new BigDecimal("1.13"), 2, RoundingMode.HALF_UP);

        Venta venta = ventaRepository.saveAndFlush(Venta.builder().usuario(gerente).sucursal(sucursal).tipo(tipo)
                .estado(estado).fecha(LocalDateTime.parse(fecha)).subtotal(subtotal).descuento(descuento)
                .ventasGravadas(gravadas).ventasExentas(exento).iva(gravado.subtract(gravadas))
                .total(gravado.add(exento)).build());

        for (L l : lineas) {
            ventaDetalleRepository.saveAndFlush(VentaDetalle.builder().venta(venta).producto(l.producto())
                    .cantidad(l.cantidad()).precio(l.producto().getPrecio()).descuento(new BigDecimal(l.descuento()))
                    .subtotal(new BigDecimal(l.bruto())).exento(l.exenta()).reglaAplicada(l.regla())
                    .costoUnitario(l.costo() == null ? null : new BigDecimal(l.costo())).build());
        }
    }

    private InventarioProducto inventarioProducto(Producto producto, Sucursal sucursal) {
        return inventarioProductoRepository.findByProductoIdAndSucursalId(producto.getId(), sucursal.getId())
                .orElseGet(() -> inventarioProductoRepository.save(InventarioProducto.builder()
                        .producto(producto).sucursal(sucursal).cantidad(BigDecimal.ZERO).build()));
    }

    private void movimientoProducto(InventarioProducto inventario, String tipo, String cantidad, String fecha,
                                    String motivo, String documento, String costoFinal) {
        movimientoProductoRepository.saveAndFlush(MovimientoProducto.builder().inventario(inventario)
                .sucursal(inventario.getSucursal()).tipo(tipo).cantidad(new BigDecimal(cantidad))
                .fecha(LocalDateTime.parse(fecha)).motivo(motivo).documento(documento)
                .costoInicial(new BigDecimal(costoFinal)).costoFinal(new BigDecimal(costoFinal)).build());
    }

    private void movimientoInsumo(InventarioMateriaPrima inventario, String tipo, String cantidad, String fecha,
                                  String motivo, String documento) {
        movimientoInventarioRepository.saveAndFlush(MovimientoInventario.builder().inventario(inventario)
                .sucursal(inventario.getSucursal()).tipo(tipo).cantidad(new BigDecimal(cantidad))
                .fecha(LocalDateTime.parse(fecha)).motivo(motivo).documento(documento).build());
    }

    private InventarioMateriaPrima insumo(String nombre, Sucursal sucursal, String existenciaActual) {
        MateriaPrima materia = materiaPrimaRepository.findAll().stream()
                .filter(m -> m.getNombre().equals(nombre)).findFirst()
                .orElseGet(() -> materiaPrimaRepository.save(MateriaPrima.builder().nombre(nombre)
                        .descripcion("d").unidadMedida("kg").build()));
        return inventarioMateriaRepository.save(InventarioMateriaPrima.builder().materiaPrima(materia)
                .sucursal(sucursal).cantidad(new BigDecimal(existenciaActual)).build());
    }

    private RequestPostProcessor como(String rol) {
        return jwt().jwt(token -> token.subject(String.valueOf(gerente.getId())).claim(SeguridadConfig.CLAIM_ROL, rol))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private JsonNode verJson(String url) throws Exception {
        MvcResult resultado = mvc.perform(get(url).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(resultado.getResponse().getContentAsString());
    }

    private static void assertDinero(String esperado, JsonNode valor) {
        assertTrue(valor != null && !valor.isNull(), "esperado " + esperado + " pero no hay valor");
        assertEquals(0, new BigDecimal(esperado).compareTo(valor.decimalValue()),
                "esperado " + esperado + " pero fue " + valor);
    }

    private static void assertVacio(JsonNode valor) {
        assertTrue(valor == null || valor.isNull(), "esperado vacío pero fue " + valor);
    }

    /** La fila cuyas dos primeras columnas valen lo indicado. */
    private static JsonNode fila(JsonNode reporte, String clave1, String valor1, String clave2, String valor2) {
        for (JsonNode f : reporte.get("filas")) {
            if (f.get(clave1).asText().equals(valor1) && f.get(clave2).asText().equals(valor2)) {
                return f;
            }
        }
        throw new AssertionError("No hay fila " + valor1 + " / " + valor2 + " en " + reporte.get("filas"));
    }

    // ================================================================ RS-01

    @Test
    @DisplayName("RS-01: cifras exactas por mes, categoría y canal; sin canceladas, anuladas ni pedidos sin entregar")
    void rs01CifrasExactas() throws Exception {
        JsonNode r = verJson(RS01);

        assertEquals("RS-01", r.get("codigo").asText());
        // Marzo y abril, tres categorías con venta en marzo (Panes, Dulces y Bebidas) y la fila del mes.
        assertEquals(4 + 4, r.get("filas").size());

        JsonNode marzoPanes = fila(r, "mes", "Marzo 2031", "categoria", "Panes IT");
        assertDinero("340.00", marzoPanes.get("ventaMostrador"));   // V2 200 + V3 50 (23:30, aun marzo) + V11 90
        assertDinero("270.00", marzoPanes.get("ventaEnLinea"));     // V13 (V8, V9 y V10 no cuentan)
        assertDinero("610.00", marzoPanes.get("total"));
        assertDinero("44.26", marzoPanes.get("participacionEnLinea"));
        assertDinero("510.00", marzoPanes.get("variacion"));        // contra febrero: 100.00

        JsonNode marzoDulces = fila(r, "mes", "Marzo 2031", "categoria", "Dulces IT");
        assertDinero("132.00", marzoDulces.get("ventaMostrador"));  // V2 100 + V12 (40.00 - 8.00)
        assertDinero("50.00", marzoDulces.get("ventaEnLinea"));
        assertDinero("182.00", marzoDulces.get("total"));
        assertDinero("27.47", marzoDulces.get("participacionEnLinea"));
        assertVacio(marzoDulces.get("variacion"));                  // no vendió en febrero

        JsonNode marzoBebidas = fila(r, "mes", "Marzo 2031", "categoria", "Bebidas IT");
        assertDinero("8.00", marzoBebidas.get("ventaMostrador"));   // exenta: 10.00 - 2.00
        assertDinero("20.00", marzoBebidas.get("ventaEnLinea"));    // exenta: no se le saca IVA
        assertDinero("28.00", marzoBebidas.get("total"));
        assertDinero("71.43", marzoBebidas.get("participacionEnLinea"));

        JsonNode marzo = fila(r, "mes", "Marzo 2031", "categoria", "Todas las categorías");
        assertDinero("480.00", marzo.get("ventaMostrador"));
        assertDinero("340.00", marzo.get("ventaEnLinea"));
        assertDinero("820.00", marzo.get("total"));
        assertDinero("41.46", marzo.get("participacionEnLinea"));
        assertDinero("720.00", marzo.get("variacion"));

        // Abril: la venta de las 00:15 del 1 de abril es de abril; Bebidas no vendió y su caída se ve (-100 %).
        JsonNode abrilPanes = fila(r, "mes", "Abril 2031", "categoria", "Panes IT");
        assertDinero("19.00", abrilPanes.get("ventaMostrador"));    // V4 10 + V15 (10.00 - 1.00)
        assertDinero("0.00", abrilPanes.get("ventaEnLinea"));
        assertDinero("19.00", abrilPanes.get("total"));
        assertDinero("0.00", abrilPanes.get("participacionEnLinea"));
        assertDinero("-96.89", abrilPanes.get("variacion"));

        JsonNode abrilDulces = fila(r, "mes", "Abril 2031", "categoria", "Dulces IT");
        assertDinero("15.00", abrilDulces.get("ventaMostrador"));   // V16 10 + V17 5
        assertDinero("20.00", abrilDulces.get("ventaEnLinea"));     // V14
        assertDinero("35.00", abrilDulces.get("total"));
        assertDinero("57.14", abrilDulces.get("participacionEnLinea"));
        assertDinero("-80.77", abrilDulces.get("variacion"));

        JsonNode abrilBebidas = fila(r, "mes", "Abril 2031", "categoria", "Bebidas IT");
        assertDinero("0.00", abrilBebidas.get("total"));
        assertDinero("-100.00", abrilBebidas.get("variacion"));

        JsonNode abril = fila(r, "mes", "Abril 2031", "categoria", "Todas las categorías");
        assertDinero("34.00", abril.get("ventaMostrador"));
        assertDinero("20.00", abril.get("ventaEnLinea"));
        assertDinero("54.00", abril.get("total"));
        assertDinero("37.04", abril.get("participacionEnLinea"));
        assertDinero("-93.41", abril.get("variacion"));

        JsonNode t = r.get("totales");
        assertEquals("Totales", t.get("mes").asText());
        assertDinero("514.00", t.get("ventaMostrador"));
        assertDinero("360.00", t.get("ventaEnLinea"));
        assertDinero("874.00", t.get("total"));
        assertDinero("41.19", t.get("participacionEnLinea"));
        assertEquals(0, t.get("ventaMostrador").decimalValue().add(t.get("ventaEnLinea").decimalValue())
                .compareTo(t.get("total").decimalValue()));
    }

    @Test
    @DisplayName("RS-01: orden por mes y categoría, con la fila del mes al final de cada mes")
    void rs01Orden() throws Exception {
        JsonNode filas = verJson(RS01).get("filas");
        List<String> orden = new ArrayList<>();
        filas.forEach(f -> orden.add(f.get("mes").asText() + " | " + f.get("categoria").asText()));
        assertEquals(List.of(
                "Marzo 2031 | Bebidas IT", "Marzo 2031 | Dulces IT", "Marzo 2031 | Panes IT",
                "Marzo 2031 | Todas las categorías",
                "Abril 2031 | Bebidas IT", "Abril 2031 | Dulces IT", "Abril 2031 | Panes IT",
                "Abril 2031 | Todas las categorías"), orden);
    }

    @Test
    @DisplayName("RS-01: el rango se toma en meses completos y un mes sin ventas aparece en cero")
    void rs01MesesCompletos() throws Exception {
        // Del 20 al 25 de marzo se toma todo marzo.
        JsonNode marzo = verJson("/reportes/RS-01?desde=2031-03-20&hasta=2031-03-25");
        assertDinero("820.00", fila(marzo, "mes", "Marzo 2031", "categoria", "Todas las categorías").get("total"));
        assertDinero("820.00", marzo.get("totales").get("total"));

        // Mayo no tiene ventas: la fila del mes sale en cero y su variación es -100 % contra abril.
        JsonNode mayo = verJson("/reportes/RS-01?desde=2031-05-01&hasta=2031-05-10");
        JsonNode filaMayo = fila(mayo, "mes", "Mayo 2031", "categoria", "Todas las categorías");
        assertDinero("0.00", filaMayo.get("total"));
        assertDinero("-100.00", filaMayo.get("variacion"));
        assertDinero("0.00", mayo.get("totales").get("total"));

        // Sin ninguna venta alrededor: todo en cero y sin variación que calcular.
        JsonNode vacio = verJson("/reportes/RS-01?desde=2030-01-05&hasta=2030-01-20");
        assertEquals(1, vacio.get("filas").size());
        assertVacio(vacio.get("filas").get(0).get("variacion"));
        assertDinero("0.00", vacio.get("totales").get("total"));
    }

    @Test
    @DisplayName("RS-01: el resultado no depende de la zona horaria del servidor (venta de las 23:30)")
    void rs01ZonaHoraria() throws Exception {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            JsonNode enUtc = verJson(RS01);
            TimeZone.setDefault(TimeZone.getTimeZone("America/El_Salvador"));
            JsonNode enLocal = verJson(RS01);

            assertEquals(enLocal.get("filas"), enUtc.get("filas"));
            assertEquals(enLocal.get("totales"), enUtc.get("totales"));
            // La venta de las 23:30 del 31 de marzo sigue en marzo en las dos zonas.
            assertDinero("340.00", fila(enUtc, "mes", "Marzo 2031", "categoria", "Panes IT").get("ventaMostrador"));
            assertDinero("19.00", fila(enUtc, "mes", "Abril 2031", "categoria", "Panes IT").get("ventaMostrador"));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    @DisplayName("RS-01 cuadra con RG-01 (ventas gravadas + exentas) y con RS-03 y RS-04 del mismo período")
    void rs01CuadraConLosDemas() throws Exception {
        JsonNode rg01 = verJson("/reportes/RG-01?desde=" + DESDE + "&hasta=" + HASTA + "&agrupacion=MES").get("totales");
        BigDecimal ventaNetaRg01 = rg01.get("ventasGravadas").decimalValue().add(rg01.get("ventasExentas").decimalValue());

        assertEquals(0, ventaNetaRg01.compareTo(verJson(RS01).get("totales").get("total").decimalValue()));
        assertEquals(0, ventaNetaRg01.compareTo(verJson(RS03).get("totales").get("ventaNeta").decimalValue()));

        JsonNode rs04 = verJson(RS04).get("totales");
        assertEquals(0, ventaNetaRg01.compareTo(
                rs04.get("ventasBrutas").decimalValue().subtract(rs04.get("descuentos").decimalValue())));
        // Y los descuentos de RG-01 (con IVA) y los de RS-04 (sin IVA) son el mismo descuento.
        assertDinero("57.37", rg01.get("descuentos"));
        assertDinero("51.00", rs04.get("descuentos"));
    }

    // ================================================================ RS-03

    @Test
    @DisplayName("RS-03: venta neta, costo guardado, margen, participación y alertas por producto, de mayor a menor margen")
    void rs03CifrasExactas() throws Exception {
        JsonNode r = verJson(RS03);
        JsonNode filas = r.get("filas");
        assertEquals(5, filas.size());

        List<String> orden = new ArrayList<>();
        filas.forEach(f -> orden.add(f.get("producto").asText()));
        assertEquals(List.of("Pan francés IT", "Concha IT", "Sin costo IT", "Galleta IT", "Gaseosa IT"), orden);

        JsonNode p = filas.get(0);
        assertEquals("Panes IT", p.get("categoria").asText());
        assertEquals(670, p.get("unidades").asInt());
        assertDinero("629.00", p.get("ventaNeta"));
        assertDinero("402.00", p.get("costo"));
        assertDinero("227.00", p.get("margenBruto"));
        assertDinero("36.09", p.get("margenPorcentaje"));
        assertDinero("83.92", p.get("participacionMargen"));
        assertEquals("", p.get("alerta").asText());

        JsonNode c = filas.get(1);
        assertEquals(105, c.get("unidades").asInt());
        assertDinero("202.00", c.get("ventaNeta"));
        assertDinero("157.50", c.get("costo"));
        assertDinero("44.50", c.get("margenBruto"));
        assertDinero("22.03", c.get("margenPorcentaje"));
        assertDinero("16.45", c.get("participacionMargen"));

        // La línea de la galleta no guardó su costo: se usó el último conocido (0.80).
        JsonNode g = filas.get(3);
        assertDinero("10.00", g.get("ventaNeta"));
        assertDinero("8.00", g.get("costo"));
        assertDinero("2.00", g.get("margenBruto"));
        assertDinero("20.00", g.get("margenPorcentaje"));
        assertDinero("0.74", g.get("participacionMargen"));

        // Costo cero: casi siempre es un costo sin registrar y el margen del 100 % engaña.
        JsonNode s = filas.get(2);
        assertDinero("5.00", s.get("ventaNeta"));
        assertDinero("0.00", s.get("costo"));
        assertDinero("100.00", s.get("margenPorcentaje"));
        assertEquals("Sin costo registrado", s.get("alerta").asText());

        // Vendida por debajo de su costo.
        JsonNode b = filas.get(4);
        assertEquals(30, b.get("unidades").asInt());
        assertDinero("28.00", b.get("ventaNeta"));
        assertDinero("36.00", b.get("costo"));
        assertDinero("-8.00", b.get("margenBruto"));
        assertDinero("-28.57", b.get("margenPorcentaje"));
        assertDinero("-2.96", b.get("participacionMargen"));
        assertEquals("Bajo el costo", b.get("alerta").asText());

        JsonNode t = r.get("totales");
        assertEquals("Totales", t.get("producto").asText());
        assertEquals(820, t.get("unidades").asInt());
        assertDinero("874.00", t.get("ventaNeta"));
        assertDinero("603.50", t.get("costo"));
        assertDinero("270.50", t.get("margenBruto"));
        assertDinero("30.95", t.get("margenPorcentaje"));
        assertDinero("100.00", t.get("participacionMargen"));
    }

    @Test
    @DisplayName("RS-03: filtra por categoría y por rango de fechas")
    void rs03Filtros() throws Exception {
        JsonNode dulces = verJson(RS03 + "&categoriaId=" + concha.getCategoria().getId());
        assertEquals(3, dulces.get("filas").size());
        assertDinero("217.00", dulces.get("totales").get("ventaNeta"));
        assertDinero("165.50", dulces.get("totales").get("costo"));
        assertDinero("51.50", dulces.get("totales").get("margenBruto"));
        assertDinero("86.41", dulces.get("filas").get(0).get("participacionMargen"));
        assertEquals("Concha IT", dulces.get("filas").get(0).get("producto").asText());

        // Solo abril: el pan vendió 10 + 10 y la concha 10.
        JsonNode abril = verJson("/reportes/RS-03?desde=2031-04-01&hasta=2031-04-30");
        JsonNode pan = abril.get("filas").get(0);
        assertEquals("Pan francés IT", pan.get("producto").asText());
        assertEquals(20, pan.get("unidades").asInt());
        assertDinero("19.00", pan.get("ventaNeta"));
        assertDinero("12.00", pan.get("costo"));

        // Febrero queda fuera de marzo-abril: la venta V1 no se suma.
        JsonNode febrero = verJson("/reportes/RS-03?desde=2031-02-01&hasta=2031-02-28");
        assertEquals(1, febrero.get("filas").size());
        assertDinero("100.00", febrero.get("totales").get("ventaNeta"));

        JsonNode vacio = verJson("/reportes/RS-03?desde=2030-01-01&hasta=2030-01-31");
        assertEquals(0, vacio.get("filas").size());
        assertDinero("0.00", vacio.get("totales").get("ventaNeta"));
        assertDinero("0.00", vacio.get("totales").get("margenPorcentaje"));
    }

    @Test
    @DisplayName("RS-03 usa el costo guardado en la venta: un costo nuevo no cambia el margen de lo ya vendido (DD-09)")
    void rs03CostoDelMomento() throws Exception {
        JsonNode antes = verJson(RS03);

        // Sube el costo del pan después de venderlo.
        movimientoProducto(inventarioProducto(pan, principal), "ENTRADA", "10", "2031-05-01T08:00",
                "Produccion #999", null, "9.99");

        JsonNode despues = verJson(RS03);
        assertEquals(antes.get("filas").get(0), despues.get("filas").get(0));
        assertDinero("402.00", despues.get("filas").get(0).get("costo"));
        assertDinero("227.00", despues.get("filas").get(0).get("margenBruto"));
    }

    @Test
    @DisplayName("la migración V29 copia a las líneas anteriores el costo de su salida de inventario, y es idempotente")
    void migracionRellenaElCosto() throws Exception {
        Venta venta = ventaRepository.saveAndFlush(Venta.builder().usuario(gerente).sucursal(principal)
                .tipo("MOSTRADOR").estado("COMPLETADA").fecha(LocalDateTime.parse("2031-06-01T10:00"))
                .subtotal(new BigDecimal("1.13")).total(new BigDecimal("1.13")).build());
        VentaDetalle linea = ventaDetalleRepository.saveAndFlush(VentaDetalle.builder().venta(venta).producto(pan)
                .cantidad(1).precio(new BigDecimal("1.13")).subtotal(new BigDecimal("1.13")).build());
        VentaDetalle yaTenia = ventaDetalleRepository.saveAndFlush(VentaDetalle.builder().venta(venta).producto(concha)
                .cantidad(1).precio(new BigDecimal("2.26")).subtotal(new BigDecimal("2.26"))
                .costoUnitario(new BigDecimal("7.0000")).build());
        movimientoProducto(inventarioProducto(pan, principal), "SALIDA", "1", "2031-06-01T10:00",
                "Venta #" + venta.getId(), null, "0.5500");
        movimientoProducto(inventarioProducto(concha, principal), "SALIDA", "1", "2031-06-01T10:00",
                "Venta #" + venta.getId(), null, "1.2500");

        String script = new String(new ClassPathResource("db/migration/V29__hu49_costo_en_venta_detalle.sql")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        jdbc.execute(script);
        jdbc.execute(script);

        assertEquals(0, new BigDecimal("0.5500").compareTo(jdbc.queryForObject(
                "SELECT costo_unitario FROM venta_detalle WHERE id = ?", BigDecimal.class, linea.getId())));
        // Lo que la línea ya guardó no se pisa.
        assertEquals(0, new BigDecimal("7.0000").compareTo(jdbc.queryForObject(
                "SELECT costo_unitario FROM venta_detalle WHERE id = ?", BigDecimal.class, yaTenia.getId())));
    }

    // ================================================================ RS-04

    @Test
    @DisplayName("RS-04: por mes y tipo de regla, ventas brutas, descuentos, margen antes y después y parte cedida")
    void rs04PorMes() throws Exception {
        JsonNode r = verJson(RS04);   // agrupación por mes (por defecto)
        JsonNode filas = r.get("filas");

        List<String> orden = new ArrayList<>();
        filas.forEach(f -> orden.add(f.get("periodo").asText() + " | " + f.get("tipoRegla").asText()));
        assertEquals(List.of(
                "Marzo 2031 | Promoción", "Marzo 2031 | Combo", "Marzo 2031 | Mayoreo", "Marzo 2031 | Sin descuento",
                "Abril 2031 | Sin regla registrada", "Abril 2031 | Sin descuento"), orden);

        JsonNode promocion = filas.get(0);
        assertEquals(100, promocion.get("unidades").asInt());
        assertDinero("100.00", promocion.get("ventasBrutas"));
        assertDinero("10.00", promocion.get("descuentos"));
        assertDinero("10.00", promocion.get("porcentajeDescuento"));
        assertDinero("40.00", promocion.get("margenAntes"));       // 100.00 - costo 60.00
        assertDinero("30.00", promocion.get("margenDespues"));
        assertDinero("25.00", promocion.get("margenCedido"));

        // El combo cedió más que todo su margen: concha 40.00 y gaseosa 10.00 (exenta) con costo 30.00 y 12.00.
        JsonNode combo = filas.get(1);
        assertEquals(30, combo.get("unidades").asInt());
        assertDinero("50.00", combo.get("ventasBrutas"));
        assertDinero("10.00", combo.get("descuentos"));
        assertDinero("20.00", combo.get("porcentajeDescuento"));
        assertDinero("8.00", combo.get("margenAntes"));
        assertDinero("-2.00", combo.get("margenDespues"));
        assertDinero("125.00", combo.get("margenCedido"));

        JsonNode mayoreo = filas.get(2);
        assertEquals(300, mayoreo.get("unidades").asInt());
        assertDinero("300.00", mayoreo.get("ventasBrutas"));
        assertDinero("30.00", mayoreo.get("descuentos"));
        assertDinero("120.00", mayoreo.get("margenAntes"));
        assertDinero("90.00", mayoreo.get("margenDespues"));
        assertDinero("25.00", mayoreo.get("margenCedido"));

        JsonNode sinDescuentoMarzo = filas.get(3);
        assertEquals(345, sinDescuentoMarzo.get("unidades").asInt());
        assertDinero("420.00", sinDescuentoMarzo.get("ventasBrutas"));
        assertDinero("0.00", sinDescuentoMarzo.get("descuentos"));
        assertDinero("0.00", sinDescuentoMarzo.get("porcentajeDescuento"));
        assertDinero("133.50", sinDescuentoMarzo.get("margenAntes"));
        assertDinero("133.50", sinDescuentoMarzo.get("margenDespues"));
        assertDinero("0.00", sinDescuentoMarzo.get("margenCedido"));

        JsonNode sinRegla = filas.get(4);
        assertEquals(10, sinRegla.get("unidades").asInt());
        assertDinero("10.00", sinRegla.get("ventasBrutas"));
        assertDinero("1.00", sinRegla.get("descuentos"));
        assertDinero("4.00", sinRegla.get("margenAntes"));
        assertDinero("3.00", sinRegla.get("margenDespues"));
        assertDinero("25.00", sinRegla.get("margenCedido"));

        JsonNode sinDescuentoAbril = filas.get(5);
        assertEquals(35, sinDescuentoAbril.get("unidades").asInt());
        assertDinero("45.00", sinDescuentoAbril.get("ventasBrutas"));
        assertDinero("16.00", sinDescuentoAbril.get("margenAntes"));

        JsonNode t = r.get("totales");
        assertEquals("Totales", t.get("periodo").asText());
        assertEquals(820, t.get("unidades").asInt());
        assertDinero("925.00", t.get("ventasBrutas"));
        assertDinero("51.00", t.get("descuentos"));
        assertDinero("5.51", t.get("porcentajeDescuento"));
        assertDinero("321.50", t.get("margenAntes"));
        assertDinero("270.50", t.get("margenDespues"));
        assertDinero("15.86", t.get("margenCedido"));
        // El margen después del descuento es el margen bruto de RS-03.
        assertEquals(0, t.get("margenDespues").decimalValue().compareTo(
                verJson(RS03).get("totales").get("margenBruto").decimalValue()));
    }

    @Test
    @DisplayName("RS-04: por semana (lunes a domingo, recortada al rango) y filtro por tipo de regla")
    void rs04PorSemanaYTipo() throws Exception {
        JsonNode semanas = verJson(RS04 + "&agrupacion=SEMANA");
        JsonNode filas = semanas.get("filas");

        List<String> periodos = new ArrayList<>();
        filas.forEach(f -> {
            if (!periodos.contains(f.get("periodo").asText())) {
                periodos.add(f.get("periodo").asText());
            }
        });
        assertEquals(List.of(
                "Semana 9: 01/03/2031 al 02/03/2031", "Semana 10: 03/03/2031 al 09/03/2031",
                "Semana 11: 10/03/2031 al 16/03/2031", "Semana 14: 31/03/2031 al 06/04/2031",
                "Semana 16: 14/04/2031 al 20/04/2031", "Semana 17: 21/04/2031 al 27/04/2031"), periodos);

        // La venta de las 23:30 del lunes 31/03 y la de las 00:15 del martes 01/04 caen en la misma semana.
        JsonNode semana14 = fila(semanas, "periodo", "Semana 14: 31/03/2031 al 06/04/2031", "tipoRegla", "Sin descuento");
        assertEquals(60, semana14.get("unidades").asInt());
        assertDinero("60.00", semana14.get("ventasBrutas"));
        assertDinero("24.00", semana14.get("margenAntes"));

        // Las semanas suman lo mismo que los meses.
        assertDinero("925.00", semanas.get("totales").get("ventasBrutas"));
        assertDinero("51.00", semanas.get("totales").get("descuentos"));
        assertDinero("270.50", semanas.get("totales").get("margenDespues"));

        JsonNode combos = verJson(RS04 + "&tipoRegla=COMBO");
        assertEquals(1, combos.get("filas").size());
        assertEquals("Combo", combos.get("filas").get(0).get("tipoRegla").asText());
        assertDinero("10.00", combos.get("totales").get("descuentos"));
        assertDinero("125.00", combos.get("totales").get("margenCedido"));

        JsonNode vacio = verJson("/reportes/RS-04?desde=2030-01-01&hasta=2030-01-31");
        assertEquals(0, vacio.get("filas").size());
        assertDinero("0.00", vacio.get("totales").get("ventasBrutas"));
        assertVacio(vacio.get("totales").get("margenCedido"));
    }

    @Test
    @DisplayName("RS-04 (HU-31.2): la liquidación por sobreproducción se agrupa, se filtra y sale con etiqueta legible")
    void rs04Liquidacion() throws Exception {
        // Junio (fuera del conjunto conocido): una liquidacion del 30 % y una promocion el mismo mes.
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-06-10T18:00",
                L.de(pan, 10, "11.30", "0.60").con("3.39", "LIQUIDACION:4"));
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-06-11T09:00",
                L.de(pan, 10, "11.30", "0.60").con("1.13", "PROMOCION:1"));
        String junio = "/reportes/RS-04?desde=2031-06-01&hasta=2031-06-30";

        List<String> orden = new ArrayList<>();
        verJson(junio).get("filas").forEach(f -> orden.add(f.get("tipoRegla").asText()));
        assertEquals(List.of("Promoción", "Liquidación por sobreproducción"), orden);

        JsonNode soloLiquidacion = verJson(junio + "&tipoRegla=LIQUIDACION");
        assertEquals(1, soloLiquidacion.get("filas").size());
        JsonNode liquidacion = soloLiquidacion.get("filas").get(0);
        assertEquals("Liquidación por sobreproducción", liquidacion.get("tipoRegla").asText());
        assertEquals(10, liquidacion.get("unidades").asInt());
        assertDinero("10.00", liquidacion.get("ventasBrutas"));
        assertDinero("3.00", liquidacion.get("descuentos"));
        assertDinero("4.00", liquidacion.get("margenAntes"));       // 10.00 - costo 6.00
        assertDinero("1.00", liquidacion.get("margenDespues"));
        assertDinero("75.00", liquidacion.get("margenCedido"));
    }

    // ================================================================ RS-02

    /**
     * Inventario conocido de marzo de 2031 (31 días), en la sucursal Principal salvo que se diga otra cosa:
     * <pre>
     *  Harina   inicial 100  produccion 33 + 11 (formula con 10 % de merma: 3 + 1 de proceso)  merma de bodega 6
     *           traslado 10 hacia Norte (no es consumo ni merma)  compra +50  [abril: +20 compra, -5 ajuste]
     *  Azúcar   inicial 40   produccion 22 + 33 (merma de proceso 2 + 3)  compra +30
     *  Levadura inicial 5    sin movimiento en marzo
     *  Canela   inicial 3    merma de bodega 3 (queda en cero)
     *  Sal      sin existencia ni movimiento (no aparece)
     *  Pan      inicial 100  ventas 60 + 20, cancelacion +5, ajuste -4, produccion +30  [abril: venta 1]
     * </pre>
     */
    private void inventarioDeMarzo() {
        Formula formula = formulaRepository.save(Formula.builder().producto(pan).nombre("Pan IT").descripcion("d")
                .cantidadProduccion(new BigDecimal("10")).porcentajeMerma(new BigDecimal("10.00")).build());
        Produccion ordenA = orden(formula, "2031-03-05T06:00");
        Produccion ordenB = orden(formula, "2031-03-20T06:00");

        InventarioMateriaPrima harina = insumo("Harina IT", principal, "105");
        movimientoInsumo(harina, "ENTRADA", "100", "2031-02-20T08:00", "Compra", "CCF-10");
        movimientoInsumo(harina, "SALIDA", "33", "2031-03-05T06:00", "Produccion #" + ordenA.getId() + " de Pan", null);
        movimientoInsumo(harina, "SALIDA", "10", "2031-03-12T09:00", "Traslado TRA-000001 hacia Norte", "TRA-000001");
        movimientoInsumo(harina, "SALIDA", "11", "2031-03-20T06:00", "Produccion #" + ordenB.getId() + " de Pan", null);
        movimientoInsumo(harina, "ENTRADA", "50", "2031-03-15T08:00", "Compra", "CCF-11");
        movimientoInsumo(harina, "SALIDA", "6", "2031-03-25T17:00", "Merma por humedad", null);
        movimientoInsumo(harina, "ENTRADA", "20", "2031-04-02T08:00", "Compra", "CCF-12");
        movimientoInsumo(harina, "SALIDA", "5", "2031-04-05T08:00", "Ajuste por conteo físico", null);

        InventarioMateriaPrima harinaNorte = insumo("Harina IT", norte, "10");
        movimientoInsumo(harinaNorte, "ENTRADA", "10", "2031-03-12T09:00", "Traslado TRA-000001 desde Principal",
                "TRA-000001");

        InventarioMateriaPrima azucar = insumo("Azúcar IT", principal, "15");
        movimientoInsumo(azucar, "ENTRADA", "40", "2031-02-15T08:00", "Compra", "CCF-20");
        movimientoInsumo(azucar, "SALIDA", "22", "2031-03-08T06:00", "Produccion #" + ordenA.getId() + " de Pan", null);
        movimientoInsumo(azucar, "ENTRADA", "30", "2031-03-10T08:00", "Compra", "CCF-21");
        movimientoInsumo(azucar, "SALIDA", "33", "2031-03-22T06:00", "Produccion #" + ordenB.getId() + " de Pan", null);

        InventarioMateriaPrima levadura = insumo("Levadura IT", principal, "5");
        movimientoInsumo(levadura, "ENTRADA", "5", "2031-01-10T08:00", "Compra", "CCF-30");

        InventarioMateriaPrima canela = insumo("Canela IT", principal, "0");
        movimientoInsumo(canela, "ENTRADA", "3", "2031-02-10T08:00", "Compra", "CCF-40");
        movimientoInsumo(canela, "SALIDA", "3", "2031-03-10T10:00", "Producto dañado o vencido", null);

        insumo("Sal IT", principal, "0");

        InventarioProducto inventarioPan = inventarioProducto(pan, principal);
        inventarioPan.setCantidad(new BigDecimal("50"));
        inventarioProductoRepository.save(inventarioPan);
        movimientoProducto(inventarioPan, "ENTRADA", "100", "2031-02-28T06:00", "Produccion #" + ordenA.getId(), null, "0.60");
        movimientoProducto(inventarioPan, "SALIDA", "60", "2031-03-05T10:00", "Venta #1001", null, "0.60");
        movimientoProducto(inventarioPan, "SALIDA", "20", "2031-03-12T10:00", "Venta #1002", null, "0.60");
        movimientoProducto(inventarioPan, "ENTRADA", "5", "2031-03-14T10:00", "Cancelacion del pedido #1003", null, "0.60");
        movimientoProducto(inventarioPan, "ENTRADA", "30", "2031-03-15T06:00", "Produccion #" + ordenB.getId(), null, "0.60");
        movimientoProducto(inventarioPan, "SALIDA", "4", "2031-03-28T18:00", "Producto dañado o vencido", null, "0.60");
        movimientoProducto(inventarioPan, "SALIDA", "1", "2031-04-02T10:00", "Venta #1004", null, "0.60");
    }

    private Produccion orden(Formula formula, String fecha) {
        return produccionRepository.save(Produccion.builder().producto(pan).formula(formula).sucursal(principal)
                .cantidad(1).estado("TERMINADO").fecha(LocalDateTime.parse(fecha))
                .fechaPlanificada(LocalDate.parse(fecha.substring(0, 10))).build());
    }

    @Test
    @DisplayName("RS-02: existencias, consumo, rotación, días, mermas de proceso y de bodega separadas, y baja rotación")
    void rs02CifrasExactas() throws Exception {
        inventarioDeMarzo();
        JsonNode r = verJson(RS02);
        JsonNode filas = r.get("filas");

        // Insumos primero, y dentro de cada tipo la baja rotación arriba (sin consumo antes que con más días).
        List<String> orden = new ArrayList<>();
        filas.forEach(f -> orden.add(f.get("nombre").asText()));
        assertEquals(List.of("Canela IT", "Levadura IT", "Harina IT", "Azúcar IT", "Pan francés IT"), orden);
        assertTrue(r.get("totales") == null || r.get("totales").isNull(), "unidades mezcladas: sin fila de totales");

        // Harina (todas las sucursales): 100 -> 100 (la sucursal Norte recibió 10 del traslado).
        JsonNode harina = filas.get(2);
        assertEquals("Insumo", harina.get("tipo").asText());
        assertEquals("kg", harina.get("unidad").asText());
        assertDinero("100.00", harina.get("existenciaInicial"));
        assertDinero("100.00", harina.get("existenciaFinal"));
        assertDinero("44.00", harina.get("consumo"));               // 33 + 11; el traslado no cuenta
        assertDinero("0.44", harina.get("rotacion"));
        assertDinero("70.45", harina.get("diasInventario"));         // 100 * 31 / 44
        assertDinero("4.00", harina.get("mermaProceso"));            // 3 + 1 con 10 % de merma esperada
        assertDinero("6.00", harina.get("mermaBodega"));             // solo el ajuste "Merma por humedad"
        assertDinero("20.00", harina.get("porcentajeMerma"));        // (4 + 6) / (44 + 6)
        assertEquals("Sí", harina.get("bajaRotacion").asText());

        JsonNode azucar = filas.get(3);
        assertDinero("40.00", azucar.get("existenciaInicial"));
        assertDinero("15.00", azucar.get("existenciaFinal"));
        assertDinero("55.00", azucar.get("consumo"));
        assertDinero("2.00", azucar.get("rotacion"));                // 55 / 27.5
        assertDinero("15.50", azucar.get("diasInventario"));
        assertDinero("5.00", azucar.get("mermaProceso"));
        assertDinero("0.00", azucar.get("mermaBodega"));
        assertDinero("9.09", azucar.get("porcentajeMerma"));
        assertEquals("", azucar.get("bajaRotacion").asText());

        // Sin consumo en el período: no hay rotación ni días que calcular y el capital está quieto.
        JsonNode levadura = filas.get(1);
        assertDinero("5.00", levadura.get("existenciaInicial"));
        assertDinero("5.00", levadura.get("existenciaFinal"));
        assertDinero("0.00", levadura.get("consumo"));
        assertVacio(levadura.get("rotacion"));
        assertVacio(levadura.get("diasInventario"));
        assertDinero("0.00", levadura.get("porcentajeMerma"));
        assertEquals("Sí", levadura.get("bajaRotacion").asText());

        // Una merma que vacía el inventario: todo lo que salió fue merma.
        JsonNode canela = filas.get(0);
        assertDinero("3.00", canela.get("existenciaInicial"));
        assertDinero("0.00", canela.get("existenciaFinal"));
        assertDinero("3.00", canela.get("mermaBodega"));
        assertDinero("0.00", canela.get("mermaProceso"));
        assertDinero("100.00", canela.get("porcentajeMerma"));

        // Producto terminado: consumo = ventas - devoluciones; la merma es el ajuste manual.
        JsonNode producto = filas.get(4);
        assertEquals("Producto terminado", producto.get("tipo").asText());
        assertDinero("100.00", producto.get("existenciaInicial"));
        assertDinero("51.00", producto.get("existenciaFinal"));      // la venta de abril no entra
        assertDinero("75.00", producto.get("consumo"));              // 60 + 20 - 5
        assertDinero("0.99", producto.get("rotacion"));
        assertDinero("31.21", producto.get("diasInventario"));
        assertDinero("0.00", producto.get("mermaProceso"));          // el sistema no registra la merma de proceso del producto
        assertDinero("4.00", producto.get("mermaBodega"));
        assertDinero("5.06", producto.get("porcentajeMerma"));
        assertEquals("Sí", producto.get("bajaRotacion").asText());
    }

    @Test
    @DisplayName("RS-02: mermas de proceso y de bodega no se mezclan (DD-06) y el traslado no es merma ni consumo")
    void rs02MermasSeparadas() throws Exception {
        inventarioDeMarzo();
        JsonNode harina = fila(verJson(RS02), "nombre", "Harina IT", "tipo", "Insumo");

        // Todo lo que salió de la harina en marzo: 33 + 11 (producción) + 10 (traslado) + 6 (ajuste).
        BigDecimal salidas = jdbc.queryForObject("""
                SELECT SUM(m.cantidad) FROM movimientos_inventario m
                JOIN inventario_materia_prima i ON i.id = m.inventario_id
                JOIN materias_primas mp ON mp.id = i.materia_prima_id
                WHERE mp.nombre = 'Harina IT' AND m.tipo = 'SALIDA'
                  AND m.fecha >= '2031-03-01' AND m.fecha < '2031-04-01'""", BigDecimal.class);
        assertEquals(0, new BigDecimal("60").compareTo(salidas));

        BigDecimal consumo = harina.get("consumo").decimalValue();
        BigDecimal mermaBodega = harina.get("mermaBodega").decimalValue();
        assertEquals(0, new BigDecimal("50.00").compareTo(consumo.add(mermaBodega)),
                "consumo + merma de bodega = salidas sin el traslado de 10");
        // La merma de proceso va dentro del consumo y no se suma otra vez a la de bodega.
        assertDinero("4.00", harina.get("mermaProceso"));
        assertDinero("6.00", harina.get("mermaBodega"));
    }

    @Test
    @DisplayName("RS-02: el umbral de baja rotación se puede cambiar y no hay parámetro de sucursal")
    void rs02Umbral() throws Exception {
        inventarioDeMarzo();

        mvc.perform(get(RS02 + "&sucursalId=1").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sucursalId").value("Parámetro no reconocido."));

        // Con 100 días de umbral, la harina (70.45) y el pan (31.21) ya no son de baja rotación;
        // lo que no se consumió sigue marcado.
        JsonNode umbral = verJson(RS02 + "&diasBajaRotacion=100");
        assertEquals("", fila(umbral, "nombre", "Harina IT", "tipo", "Insumo").get("bajaRotacion").asText());
        assertEquals("", fila(umbral, "nombre", "Pan francés IT", "tipo", "Producto terminado").get("bajaRotacion").asText());
        assertEquals("Sí", fila(umbral, "nombre", "Levadura IT", "tipo", "Insumo").get("bajaRotacion").asText());
        assertEquals("Sí", fila(umbral, "nombre", "Canela IT", "tipo", "Insumo").get("bajaRotacion").asText());

        // Otro período: en abril solo se movió lo de abril (y ninguna merma de marzo se arrastra).
        JsonNode abril = verJson("/reportes/RS-02?desde=2031-04-01&hasta=2031-04-30");
        JsonNode harinaAbril = fila(abril, "nombre", "Harina IT", "tipo", "Insumo");
        assertDinero("100.00", harinaAbril.get("existenciaInicial"));   // 90 en Principal + 10 en Norte
        assertDinero("115.00", harinaAbril.get("existenciaFinal"));     // 105 + 10
        assertDinero("0.00", harinaAbril.get("consumo"));
        assertDinero("5.00", harinaAbril.get("mermaBodega"));        // el ajuste de abril

        JsonNode vacio = verJson("/reportes/RS-02?desde=2030-01-01&hasta=2030-01-31");
        assertEquals(0, vacio.get("filas").size());
    }

    // ================================================================ consistencia JSON = PDF = XLSX

    @Test
    @DisplayName("RS-01: el JSON, el PDF y el XLSX con los mismos parámetros traen las mismas cifras")
    void consistenciaRs01() throws Exception {
        consistencia("RS-01", RS01, "ventas-mensuales-categoria-canal", "Meses: 01/03/2031 al 30/04/2031");
    }

    @Test
    @DisplayName("RS-02: el JSON, el PDF y el XLSX con los mismos parámetros traen las mismas cifras")
    void consistenciaRs02() throws Exception {
        inventarioDeMarzo();
        consistencia("RS-02", RS02, "rotacion-inventario-mermas", "Período: 01/03/2031 al 31/03/2031");
    }

    @Test
    @DisplayName("RS-03: el JSON, el PDF y el XLSX con los mismos parámetros traen las mismas cifras")
    void consistenciaRs03() throws Exception {
        consistencia("RS-03", RS03, "rentabilidad-por-producto", "Período: 01/03/2031 al 30/04/2031");
    }

    @Test
    @DisplayName("RS-04: el JSON, el PDF y el XLSX con los mismos parámetros traen las mismas cifras")
    void consistenciaRs04() throws Exception {
        consistencia("RS-04", RS04, "descuentos-frente-al-margen", "Período: 01/03/2031 al 30/04/2031");
    }

    private void consistencia(String codigo, String urlPantalla, String slug, String parametroEnPdf) throws Exception {

        String consulta = urlPantalla.substring(urlPantalla.indexOf('?'));
        JsonNode pantalla = verJson(urlPantalla);
        assertTrue(pantalla.get("filas").size() > 0);

        MvcResult pdfRespuesta = mvc.perform(get("/reportes/" + codigo + "/pdf" + consulta).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        MvcResult xlsxRespuesta = mvc.perform(get("/reportes/" + codigo + "/xlsx" + consulta).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();

        String base = codigo + "_" + slug + "_" + consulta.replaceAll(".*desde=([0-9-]+)&hasta=([0-9-]+).*", "$1_$2");
        assertEquals("attachment; filename=\"" + base + ".pdf\"",
                pdfRespuesta.getResponse().getHeader("Content-Disposition"));
        assertEquals("attachment; filename=\"" + base + ".xlsx\"",
                xlsxRespuesta.getResponse().getHeader("Content-Disposition"));
        byte[] pdf = pdfRespuesta.getResponse().getContentAsByteArray();
        byte[] xlsx = xlsxRespuesta.getResponse().getContentAsByteArray();

        Files.createDirectories(MUESTRAS);
        Files.write(MUESTRAS.resolve(base + ".pdf"), pdf);
        Files.write(MUESTRAS.resolve(base + ".xlsx"), xlsx);

        List<ColumnaReporte> columnas = new ArrayList<>();
        pantalla.get("columnas").forEach(c -> columnas.add(ColumnaReporte.de(
                c.get("clave").asText(), c.get("titulo").asText(), TipoColumna.valueOf(c.get("tipo").asText()))));
        List<JsonNode> filas = new ArrayList<>();
        pantalla.get("filas").forEach(filas::add);
        JsonNode totales = pantalla.get("totales");
        boolean conTotales = totales != null && !totales.isNull();

        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet hoja = libro.getSheetAt(0);
            int encabezado = hoja.getPaneInformation().getHorizontalSplitPosition() - 1;
            for (int i = 0; i < columnas.size(); i++) {
                assertEquals(columnas.get(i).titulo(), hoja.getRow(encabezado).getCell(i).getStringCellValue());
            }
            for (int i = 0; i < filas.size(); i++) {
                compararFilaXlsx(hoja.getRow(encabezado + 1 + i), columnas, filas.get(i));
            }
            if (conTotales) {
                compararFilaXlsx(hoja.getRow(encabezado + 1 + filas.size()), columnas, totales);
            }
            assertEquals(encabezado + 1 + filas.size() + (conTotales ? 1 : 0), hoja.getLastRowNum() + 1,
                    "sin filas de más");
        }

        String textoPdf = normalizar(PdfReporteExportadorTest.texto(pdf));
        for (JsonNode fila : filas) {
            assertTrue(textoPdf.contains(normalizar(lineaDe(columnas, fila))),
                    "Falta en el PDF: " + lineaDe(columnas, fila) + "\n" + textoPdf);
        }
        if (conTotales) {
            assertTrue(textoPdf.contains(normalizar(lineaDe(columnas, totales))),
                    "Falta en el PDF: " + lineaDe(columnas, totales) + "\n" + textoPdf);
        }
        assertTrue(textoPdf.contains("Panadería SigPan"), textoPdf);
        assertTrue(textoPdf.contains(codigo + " · " + pantalla.get("nombre").asText()), textoPdf);
        assertTrue(textoPdf.contains(parametroEnPdf), textoPdf);
        assertTrue(textoPdf.contains("Ana María Gerente"), textoPdf);
    }

    private static void compararFilaXlsx(Row fila, List<ColumnaReporte> columnas, JsonNode esperada) {
        for (int i = 0; i < columnas.size(); i++) {
            ColumnaReporte columna = columnas.get(i);
            JsonNode valor = esperada.get(columna.clave());
            Cell celda = fila.getCell(i);
            if (valor == null || valor.isNull()) {
                assertTrue(celda == null || celda.getCellType() == CellType.BLANK,
                        columna.clave() + ": se esperaba vacío");
                continue;
            }
            switch (columna.tipo()) {
                case TEXTO -> assertEquals(valor.asText(), celda == null ? "" : celda.getStringCellValue());
                case ENTERO -> assertEquals(valor.asLong(), (long) celda.getNumericCellValue());
                default -> assertEquals(0, valor.decimalValue().compareTo(
                                BigDecimal.valueOf(celda.getNumericCellValue()).setScale(2, RoundingMode.HALF_UP)),
                        columna.clave() + ": " + valor + " vs " + celda.getNumericCellValue());
            }
        }
    }

    private static String lineaDe(List<ColumnaReporte> columnas, JsonNode fila) {
        List<String> celdas = new ArrayList<>();
        for (ColumnaReporte columna : columnas) {
            JsonNode valor = fila.get(columna.clave());
            if (valor == null || valor.isNull()) {
                celdas.add("");
                continue;
            }
            Object objeto = switch (columna.tipo()) {
                case TEXTO -> valor.asText();
                case ENTERO -> valor.asLong();
                default -> valor.decimalValue();
            };
            celdas.add(FormateadorValores.formatear(columna.tipo(), objeto));
        }
        return String.join(" ", celdas);
    }

    private static String normalizar(String texto) {
        return texto.replaceAll("\\s+", " ");
    }

    // ================================================================ validación y autorización

    @Test
    @DisplayName("parámetros inválidos: 400 con un mensaje en español por campo")
    void validacion() throws Exception {
        mvc.perform(get("/reportes/RS-04?desde=2031-03-01&hasta=2031-04-30&agrupacion=ANIO&tipoRegla=X")
                        .with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.agrupacion").value(org.hamcrest.Matchers.containsString("no es válida")))
                .andExpect(jsonPath("$.errors.tipoRegla").value(org.hamcrest.Matchers.containsString("no es válida")));

        mvc.perform(get("/reportes/RS-02?desde=2031-03-01&hasta=2031-03-31&diasBajaRotacion=0")
                        .with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.diasBajaRotacion").value(org.hamcrest.Matchers.containsString("menor")));

        mvc.perform(get("/reportes/RS-03?desde=2031-04-30&hasta=2031-03-01").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.hasta").value("La fecha final no puede ser anterior a la inicial."));

        mvc.perform(get("/reportes/RS-01?desde=2031-03-01&hasta=2031-04-30&categoria=1").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.categoria").value("Parámetro no reconocido."));
    }

    @Test
    @DisplayName("el contrato de cada reporte trae sus parámetros, columnas y la categoría sumarizada")
    void contrato() throws Exception {
        mvc.perform(get("/reportes").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo=='RS-01')].categoria").value("SUMARIZADO"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-01')].parametros[0].tipo").value("RANGO_FECHAS"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-01')].columnas[6].clave").value("variacion"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-02')].parametros[1].clave").value("diasBajaRotacion"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-02')].parametros[1].tipo").value("ENTERO"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-03')].parametros[1].clave").value("categoriaId"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-03')].parametros[1].opciones[?(@.etiqueta=='Dulces IT')]")
                        .isNotEmpty())
                .andExpect(jsonPath("$[?(@.codigo=='RS-03')].exponeCostos").value(true))
                .andExpect(jsonPath("$[?(@.codigo=='RS-04')].parametros[2].opciones[2].etiqueta").value("Mayoreo"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-04')].parametros[2].opciones[3].valor").value("LIQUIDACION"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-04')].parametros[2].opciones[3].etiqueta")
                        .value("Liquidación por sobreproducción"))
                .andExpect(jsonPath("$[?(@.codigo=='RS-04')].exponeCostos").value(true));
    }

    @Test
    @DisplayName("autorización por contrato: RS-01, RS-03 y RS-04 solo el administrador; RS-02 también producción y bodega")
    void autorizacion() throws Exception {
        String consulta = "?desde=" + DESDE + "&hasta=" + HASTA;

        // El administrador genera los cuatro en las tres salidas.
        for (String codigo : List.of("RS-01", "RS-02", "RS-03", "RS-04")) {
            for (String salida : List.of("", "/pdf", "/xlsx")) {
                mvc.perform(get("/reportes/" + codigo + salida + consulta).accept("*/*").with(como(Roles.ADMINISTRADOR)))
                        .andExpect(status().isOk());
            }
        }

        // RS-02 también lo generan el jefe de producción y el bodeguero y el catálogo se lo ofrece.
        for (String rol : List.of(Roles.JEFE_PRODUCCION, Roles.BODEGUERO)) {
            for (String salida : List.of("", "/pdf", "/xlsx")) {
                mvc.perform(get("/reportes/RS-02" + salida + consulta).accept("*/*").with(como(rol)))
                        .andExpect(status().isOk());
            }
            mvc.perform(get("/reportes").with(como(rol)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.codigo=='RS-02')]").isNotEmpty());
        }

        // Los demás roles no: el contrato responde 403 y el catálogo no se lo ofrece.
        for (String rol : List.of(Roles.JEFE_PRODUCCION, Roles.BODEGUERO, Roles.DESPACHADOR)) {
            for (String codigo : List.of("RS-01", "RS-03", "RS-04")) {
                for (String salida : List.of("", "/pdf", "/xlsx")) {
                    mvc.perform(get("/reportes/" + codigo + salida + consulta).with(como(rol)))
                            .andExpect(status().isForbidden());
                }
            }
            mvc.perform(get("/reportes").with(como(rol)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.codigo=='RS-01')]").isEmpty())
                    .andExpect(jsonPath("$[?(@.codigo=='RS-03')]").isEmpty())
                    .andExpect(jsonPath("$[?(@.codigo=='RS-04')]").isEmpty());
        }
        for (String salida : List.of("", "/pdf", "/xlsx")) {
            mvc.perform(get("/reportes/RS-02" + salida + consulta).with(como(Roles.DESPACHADOR)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get("/reportes").with(como(Roles.DESPACHADOR)))
                .andExpect(jsonPath("$[?(@.codigo=='RS-02')]").isEmpty());

        // El cajero y el cliente no pasan ni la ruta; sin token, 401.
        for (String rol : List.of(Roles.CAJERO, Roles.CLIENTE)) {
            for (String codigo : List.of("RS-01", "RS-02", "RS-03", "RS-04")) {
                mvc.perform(get("/reportes/" + codigo + consulta).with(como(rol))).andExpect(status().isForbidden());
            }
        }
        mvc.perform(get("/reportes/RS-03" + consulta)).andExpect(status().isUnauthorized());
    }
}
