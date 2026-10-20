package ues.edu.sv.panaderia.reportes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HU-46: reportes generales RG-02, RG-03 y RG-04 contra PostgreSQL real con datos conocidos (año 2031).
 *
 * <pre>
 * RG-02  precios_producto_historial (la línea de tiempo se reescribe a mano; el disparador la abre al insertar)
 *   PAN-001 Pan francés RG (Panes RG)   -inf 0.20 | 2031-02-01 10:00 0.22 | 2031-06-01 08:00 0.25   exist. PRI 70 + NOR 20
 *           kardex PRI: +150 (02-10), -50 (02-20), -30 (06-10)
 *   PAN-002 Concha RG (Dulces RG) REVENTA, exenta, sin tienda      2031-05-15 12:00 0.90 | 2031-07-01 1.00
 *   PAN-003 Pastel RG (Dulces RG) activo sin ningún canal, escala 12.00 > 10.00      -inf 10.00
 *   PAN-004 Descontinuado RG (Panes RG) inactivo                                      -inf 5.00
 *   PAN-005 Sin precio RG (Vieja RG, categoría inactiva)                              -inf 0.00
 *
 * RG-03  Harina RG kg min 50: PRI +100@0.50 (01-10), +100 (02-01, prom 0.60), -120 (02-20), +40 (03-10, prom 0.7333);
 *                             NOR +10@0.80 (03-05)
 *        Azúcar RG kg min 20: PRI +15@2.00 (01-05)   Sal RG min 1: PRI 5 sin kardex   Aceite RG min 10: sin inventario
 *        Levadura RG: inactiva, sin existencia (no aparece)
 *
 * RG-04  Beto (bloqueado, contraseña, 1 pedido 10.00) · Carla (Google, 2 pedidos 40.00 + 25.50; pendiente, cancelado y
 *        mostrador no cuentan) · Diana (inactiva, sin pedidos) · Edgar (bloqueo vencido = activa) · un administrador
 *        con un pedido en línea (no es cliente)
 * </pre>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportesGeneralesIntegracionTest {

    private static final Path MUESTRAS = Path.of("D:/sigpan-wt/k-rg/muestras");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private VentaRepository ventaRepository;
    @Autowired
    private SucursalRepository sucursalRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RolRepository rolRepository;

    private Usuario admin;
    private Sucursal principal;
    private Sucursal norte;

    private int catPanes;
    private int catDulces;
    private int catVieja;
    private int pan1;
    private int pan2;
    private int pan3;
    private int pan4;
    private int pan5;

    @BeforeEach
    void datos() {
        Rol rolAdmin = rol(Roles.ADMINISTRADOR);
        admin = usuarioRepository.save(Usuario.builder().nombre("Ana María Gerente")
                .email("ana.gerente@generales.test").password("x").rol(rolAdmin).build());
        principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();
        norte = sucursalRepository.save(Sucursal.builder().nombre("Norte").codigo("NOR").build());

        catalogo();
        materiaPrima();
        clientes();
    }

    private Rol rol(String nombre) {
        return rolRepository.findByNombre(nombre).orElseGet(() -> rolRepository.save(Rol.builder().nombre(nombre).build()));
    }

    // ---------------------------------------------------------------- datos de RG-02

    private void catalogo() {
        catPanes = categoria("Panes RG", true);
        catDulces = categoria("Dulces RG", true);
        catVieja = categoria("Vieja RG", false);

        pan1 = producto("PAN-001", "Pan francés RG", catPanes, "0.25", true, true, true, false, "PAN_FRANCES", "ELABORADO");
        pan2 = producto("PAN-002", "Concha RG", catDulces, "1.00", true, true, false, true, "PAN_DULCE", "REVENTA");
        pan3 = producto("PAN-003", "Pastel RG", catDulces, "10.00", true, false, false, false, "PASTELERIA", "ELABORADO");
        pan4 = producto("PAN-004", "Descontinuado RG", catPanes, "5.00", false, true, true, false, "PAN_DULCE", "ELABORADO");
        pan5 = producto("PAN-005", "Sin precio RG", catVieja, "0.00", true, true, true, false, "BOCADILLOS", "ELABORADO");

        linea(pan1, "0.20", "2031-02-01T10:00", "0.22", "2031-06-01T08:00", "0.25");
        linea(pan2, null, "2031-05-15T12:00", "0.90", "2031-07-01T00:00", "1.00");
        linea(pan3, "10.00");
        linea(pan4, "5.00");
        linea(pan5, "0.00");

        jdbc.update("INSERT INTO escala_precio (producto_id, cantidad_minima, precio_unitario, activo) VALUES (?, 10, 12.00, TRUE)", pan3);
        jdbc.update("INSERT INTO escala_precio (producto_id, cantidad_minima, precio_unitario, activo) VALUES (?, 10, 99.00, FALSE)", pan1);

        int invPri = inventarioProducto(pan1, principal.getId(), "70.000");
        inventarioProducto(pan1, norte.getId(), "20.000");
        movimientoProducto(invPri, "ENTRADA", "150", "2031-02-10T09:00");
        movimientoProducto(invPri, "SALIDA", "50", "2031-02-20T09:00");
        movimientoProducto(invPri, "SALIDA", "30", "2031-06-10T09:00");
    }

    private int categoria(String nombre, boolean activa) {
        return jdbc.queryForObject("INSERT INTO categorias (activo, nombre, descripcion) VALUES (?, ?, ?) RETURNING id",
                Integer.class, activa, nombre, nombre);
    }

    private int producto(String codigo, String nombre, int categoria, String precio, boolean activo, boolean pos,
                         boolean tienda, boolean exento, String especialidad, String tipo) {
        return jdbc.queryForObject("""
                INSERT INTO productos (categoria_id, codigo, nombre, precio, activo, disponible_pos, disponible_tienda,
                                       exento_iva, stock_minimo, unidad_venta, especialidad, tipo)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, 'unidad', ?, ?) RETURNING id
                """, Integer.class, categoria, codigo, nombre, new BigDecimal(precio), activo, pos, tienda, exento,
                especialidad, tipo);
    }

    /** Reescribe la línea de tiempo: precio base desde siempre y luego pares (fecha, precio). Sin base, empieza en el primer par. */
    private void linea(int productoId, String base, String... fechaYPrecio) {
        jdbc.update("DELETE FROM precios_producto_historial WHERE producto_id = ?", productoId);
        if (base != null) {
            jdbc.update("INSERT INTO precios_producto_historial (producto_id, precio, vigente_desde) VALUES (?, ?, '-infinity'::timestamp)",
                    productoId, new BigDecimal(base));
        }
        for (int i = 0; i < fechaYPrecio.length; i += 2) {
            jdbc.update("INSERT INTO precios_producto_historial (producto_id, precio, vigente_desde) VALUES (?, ?, ?)",
                    productoId, new BigDecimal(fechaYPrecio[i + 1]), Timestamp.valueOf(LocalDateTime.parse(fechaYPrecio[i])));
        }
    }

    private int inventarioProducto(int productoId, int sucursalId, String cantidad) {
        return jdbc.queryForObject("""
                INSERT INTO inventario_producto (producto_id, sucursal_id, cantidad, fecha_actualizacion)
                VALUES (?, ?, ?, now()) RETURNING id
                """, Integer.class, productoId, sucursalId, new BigDecimal(cantidad));
    }

    private void movimientoProducto(int inventarioId, String tipo, String cantidad, String fecha) {
        jdbc.update("""
                INSERT INTO movimientos_producto (inventario_id, sucursal_id, tipo, cantidad, fecha, costo_inicial, costo_final)
                SELECT id, sucursal_id, ?, ?, ?, 0, 0 FROM inventario_producto WHERE id = ?
                """, tipo, new BigDecimal(cantidad), Timestamp.valueOf(LocalDateTime.parse(fecha)), inventarioId);
    }

    // ---------------------------------------------------------------- datos de RG-03

    private void materiaPrima() {
        int harina = insumo("Harina RG", "kg", "50", true);
        int azucar = insumo("Azúcar RG", "kg", "20", true);
        int sal = insumo("Sal RG", "kg", "1", true);
        insumo("Aceite RG", "litro", "10", true);
        insumo("Levadura RG", "kg", "5", false);

        int harinaPri = inventarioInsumo(harina, principal.getId(), "120.000");
        int harinaNor = inventarioInsumo(harina, norte.getId(), "10.000");
        movimientoInsumo(harinaPri, "ENTRADA", "100", "0.50", "2031-01-10T08:00");
        movimientoInsumo(harinaPri, "ENTRADA", "100", "0.60", "2031-02-01T08:00");
        movimientoInsumo(harinaPri, "SALIDA", "120", "0.60", "2031-02-20T08:00");
        movimientoInsumo(harinaPri, "ENTRADA", "40", "0.7333", "2031-03-10T08:00");
        movimientoInsumo(harinaNor, "ENTRADA", "10", "0.80", "2031-03-05T08:00");

        int azucarPri = inventarioInsumo(azucar, principal.getId(), "15.000");
        movimientoInsumo(azucarPri, "ENTRADA", "15", "2.00", "2031-01-05T08:00");

        inventarioInsumo(sal, principal.getId(), "5.000");
    }

    private int insumo(String nombre, String unidad, String minimo, boolean activo) {
        return jdbc.queryForObject("""
                INSERT INTO materias_primas (nombre, unidad_medida, descripcion, stock_minimo, precio, activo)
                VALUES (?, ?, ?, ?, 0, ?) RETURNING id
                """, Integer.class, nombre, unidad, nombre, new BigDecimal(minimo), activo);
    }

    private int inventarioInsumo(int materiaId, int sucursalId, String cantidad) {
        return jdbc.queryForObject("""
                INSERT INTO inventario_materia_prima (materia_prima_id, sucursal_id, cantidad, fecha_actualizacion)
                VALUES (?, ?, ?, now()) RETURNING id
                """, Integer.class, materiaId, sucursalId, new BigDecimal(cantidad));
    }

    private void movimientoInsumo(int inventarioId, String tipo, String cantidad, String costoFinal, String fecha) {
        jdbc.update("""
                INSERT INTO movimientos_inventario (inventario_id, sucursal_id, tipo, cantidad, fecha, costo_inicial, costo_final)
                SELECT id, sucursal_id, ?, ?, ?, ?, ? FROM inventario_materia_prima WHERE id = ?
                """, tipo, new BigDecimal(cantidad), Timestamp.valueOf(LocalDateTime.parse(fecha)),
                new BigDecimal(costoFinal), new BigDecimal(costoFinal), inventarioId);
    }

    // ---------------------------------------------------------------- datos de RG-04

    private void clientes() {
        Rol cliente = rol(Roles.CLIENTE);

        Usuario carla = cliente("Carla Cliente", "carla@rg04.test", "7000-0001", cliente, true);
        Usuario beto = cliente("Beto Bloqueado", "beto@rg04.test", null, cliente, true);
        cliente("Diana Inactiva", "diana@rg04.test", null, cliente, false);
        Usuario edgar = cliente("Edgar Expirado", "edgar@rg04.test", "7000-0004", cliente, true);

        jdbc.update("UPDATE usuarios SET bloqueado_hasta = now() + interval '1 hour', intentos_fallidos = 5 WHERE id = ?", beto.getId());
        jdbc.update("UPDATE usuarios SET bloqueado_hasta = now() - interval '1 hour' WHERE id = ?", edgar.getId());

        alta(carla, "Registro de cliente con Google", "2031-01-15T10:00");
        alta(beto, "Registro de cliente", "2031-02-01T11:00");
        alta(edgar, "Registro de cliente", "2031-03-01T12:00");
        // Una cuenta creada por un administrador deja el registro a nombre del administrador: no es "alta propia".
        alta(admin, "Se creo un nuevo usuario", "2031-03-02T12:00");

        pedido(carla, "EN_LINEA", "ENTREGADO", "2031-02-01T09:00", "40.00");
        pedido(carla, "EN_LINEA", "ENTREGADO", "2031-03-10T09:00", "25.50");
        pedido(carla, "EN_LINEA", "PENDIENTE", "2031-03-11T09:00", "99.00");
        pedido(carla, "EN_LINEA", "CANCELADO", "2031-03-12T09:00", "50.00");
        pedido(carla, "MOSTRADOR", "COMPLETADA", "2031-03-13T09:00", "7.00");
        pedido(beto, "EN_LINEA", "ENTREGADO", "2031-04-01T09:00", "10.00");
        pedido(admin, "EN_LINEA", "ENTREGADO", "2031-04-02T09:00", "500.00");
    }

    private Usuario cliente(String nombre, String correo, String telefono, Rol rol, boolean activo) {
        return usuarioRepository.save(Usuario.builder().nombre(nombre).email(correo).telefono(telefono)
                .password("SECRETO-HASH-123").rol(rol).activo(activo).build());
    }

    private void alta(Usuario usuario, String mensaje, String fecha) {
        jdbc.update("""
                INSERT INTO logs (evento_id, usuario_id, mensaje, fecha)
                SELECT id, ?, ?, ? FROM eventos WHERE titulo = 'CREAR_CUENTA' ORDER BY id LIMIT 1
                """, usuario.getId(), mensaje, Timestamp.valueOf(LocalDateTime.parse(fecha)));
    }

    private void pedido(Usuario usuario, String tipo, String estado, String fecha, String total) {
        BigDecimal t = new BigDecimal(total);
        ventaRepository.saveAndFlush(Venta.builder().usuario(usuario).sucursal(principal).tipo(tipo).estado(estado)
                .fecha(LocalDateTime.parse(fecha)).subtotal(t).descuento(BigDecimal.ZERO).ventasGravadas(t)
                .ventasExentas(BigDecimal.ZERO).iva(BigDecimal.ZERO).total(t).build());
    }

    // ---------------------------------------------------------------- utilidades

    private RequestPostProcessor como(String rol) {
        return jwt().jwt(token -> token.subject(String.valueOf(admin.getId())).claim(SeguridadConfig.CLAIM_ROL, rol))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private JsonNode verJson(String url) throws Exception {
        MvcResult resultado = mvc.perform(get(url).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(resultado.getResponse().getContentAsString());
    }

    private static void assertDinero(String esperado, JsonNode valor) {
        assertEquals(0, new BigDecimal(esperado).compareTo(valor.decimalValue()),
                "esperado " + esperado + " pero fue " + valor);
    }

    private static JsonNode fila(JsonNode reporte, String clave, String valor) {
        for (JsonNode fila : reporte.get("filas")) {
            if (valor.equals(fila.get(clave).asText())) {
                return fila;
            }
        }
        throw new AssertionError("No hay fila con " + clave + " = " + valor + " en " + reporte.get("filas"));
    }

    private static List<String> columna(JsonNode reporte, String clave) {
        List<String> valores = new ArrayList<>();
        reporte.get("filas").forEach(f -> valores.add(f.get(clave).asText()));
        return valores;
    }

    // ================================================================ RG-02

    @Test
    @DisplayName("RG-02 a una fecha pasada muestra el precio que regía entonces y solo los productos que ya existían")
    void rg02PrecioALaFechaDeCorte() throws Exception {
        // 2031-03-01: Pan francés cuesta 0.22 (cambió el 01/02); la Concha todavía no existía; el Pastel y el producto sin precio sí.
        JsonNode marzo = verJson("/reportes/RG-02?corte=2031-03-01");
        assertEquals("RG-02", marzo.get("codigo").asText());
        assertEquals(List.of("Pastel RG", "Pan francés RG", "Sin precio RG"), columna(marzo, "producto"));
        JsonNode pan = fila(marzo, "codigo", "PAN-001");
        assertDinero("0.22", pan.get("precio"));
        assertEquals("2031-02-01", pan.get("vigenteDesde").asText());
        assertEquals("Panes RG", pan.get("categoria").asText());
        assertEquals("Pan francés", pan.get("especialidad").asText());
        assertEquals("Elaborado", pan.get("tipo").asText());
        assertEquals("Sí", pan.get("disponiblePos").asText());
        assertEquals("Sí", pan.get("disponibleTienda").asText());
        assertEquals("No", pan.get("exentoIva").asText());
        assertEquals("Sí", pan.get("activo").asText());
        assertEquals("Sin observaciones", pan.get("observaciones").asText());
        // Existencia al 01/03: 70 actuales + 30 que salieron en junio + 20 de Norte = 120
        assertDinero("120", pan.get("existencia"));

        JsonNode pastel = fila(marzo, "codigo", "PAN-003");
        assertDinero("10.00", pastel.get("precio"));
        assertTrue(pastel.get("vigenteDesde").isNull(), "precio de siempre: sin fecha de inicio");
        assertEquals("Activo sin canal de venta; Escala de precio mayor al precio base", pastel.get("observaciones").asText());
        assertEquals("No", pastel.get("disponiblePos").asText());
        assertDinero("0", pastel.get("existencia"));

        JsonNode sinPrecio = fila(marzo, "codigo", "PAN-005");
        assertDinero("0.00", sinPrecio.get("precio"));
        assertEquals("Precio en cero; Categoría inactiva", sinPrecio.get("observaciones").asText());

        assertEquals("Totales", marzo.get("totales").get("codigo").asText());
        assertEquals("3 productos", marzo.get("totales").get("producto").asText());
    }

    @Test
    @DisplayName("RG-02: el precio cambia en el borde del día de corte y la existencia se reconstruye con el kardex")
    void rg02BordesDelCorte() throws Exception {
        // Antes del primer cambio: el precio de siempre
        assertDinero("0.20", fila(verJson("/reportes/RG-02?corte=2031-01-31"), "codigo", "PAN-001").get("precio"));
        // El cambio fue el 01/02 a las 10:00: el día de corte se cuenta completo
        assertDinero("0.22", fila(verJson("/reportes/RG-02?corte=2031-02-01"), "codigo", "PAN-001").get("precio"));
        // El 01/06 a las 08:00 subió a 0.25
        JsonNode junio = verJson("/reportes/RG-02?corte=2031-06-01");
        assertDinero("0.25", fila(junio, "codigo", "PAN-001").get("precio"));
        assertDinero("0.90", fila(junio, "codigo", "PAN-002").get("precio"));
        assertEquals("Reventa", fila(junio, "codigo", "PAN-002").get("tipo").asText());
        assertEquals("Sí", fila(junio, "codigo", "PAN-002").get("exentoIva").asText());
        assertEquals("No", fila(junio, "codigo", "PAN-002").get("disponibleTienda").asText());
        // la salida de 30 del 10/06 todavía no había ocurrido: 70 + 30 + 20
        assertDinero("120", fila(junio, "codigo", "PAN-001").get("existencia"));
        // después de la salida coincide con la existencia actual: 70 + 20
        assertDinero("90", fila(verJson("/reportes/RG-02?corte=2031-06-10"), "codigo", "PAN-001").get("existencia"));
        // antes de la salida del 20/02: 100 + 50 + 20 + 30... = 70 + 30 + 50 + 20
        assertDinero("170", fila(verJson("/reportes/RG-02?corte=2031-02-15"), "codigo", "PAN-001").get("existencia"));
        // la Concha existe desde el 15/05 con 0.90 y el 01/07 pasa a 1.00
        assertDinero("1.00", fila(verJson("/reportes/RG-02?corte=2031-07-15"), "codigo", "PAN-002").get("precio"));
        assertEquals("2031-07-01", fila(verJson("/reportes/RG-02?corte=2031-07-15"), "codigo", "PAN-002").get("vigenteDesde").asText());
    }

    @Test
    @DisplayName("RG-02: filtros de categoría e inactivos, y vacío sin productos")
    void rg02Filtros() throws Exception {
        JsonNode todos = verJson("/reportes/RG-02?corte=2031-07-15&incluirInactivos=true");
        assertEquals(5, todos.get("filas").size());
        assertEquals("Descontinuado RG", fila(todos, "codigo", "PAN-004").get("producto").asText());
        assertEquals("No", fila(todos, "codigo", "PAN-004").get("activo").asText());
        assertEquals("5 productos", todos.get("totales").get("producto").asText());

        JsonNode sinInactivos = verJson("/reportes/RG-02?corte=2031-07-15");
        assertEquals(4, sinInactivos.get("filas").size());
        assertFalse(columna(sinInactivos, "codigo").contains("PAN-004"));

        JsonNode panes = verJson("/reportes/RG-02?corte=2031-07-15&categoriaId=" + catPanes);
        assertEquals(List.of("PAN-001"), columna(panes, "codigo"));
        assertEquals("1 producto", panes.get("totales").get("producto").asText());
        JsonNode panesConInactivos = verJson("/reportes/RG-02?corte=2031-07-15&incluirInactivos=true&categoriaId=" + catPanes);
        assertEquals(List.of("PAN-004", "PAN-001"), columna(panesConInactivos, "codigo"));

        // Una categoría sin productos activos o una sola categoría con inactivos.
        JsonNode vacio = verJson("/reportes/RG-02?corte=2031-07-15&categoriaId=" + catVieja + "&incluirInactivos=true");
        assertEquals(List.of("PAN-005"), columna(vacio, "codigo"));

        mvc.perform(get("/reportes/RG-02?corte=ayer").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.corte").value(org.hamcrest.Matchers.containsString("fecha válida")));
        mvc.perform(get("/reportes/RG-02?categoriaId=99999").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("el disparador abre un período de precio al crear el producto y al cambiar el precio, no con otros cambios")
    void historialDePrecios() {
        int id = producto("PAN-900", "Producto nuevo RG", catPanes, "3.00", true, true, true, false, "PAN_DULCE", "ELABORADO");
        assertEquals(1, filasHistorial(id));

        jdbc.update("UPDATE productos SET nombre = 'Otro nombre RG' WHERE id = ?", id);
        assertEquals(1, filasHistorial(id), "renombrar no abre un período de precio");
        jdbc.update("UPDATE productos SET precio = 3.00 WHERE id = ?", id);
        assertEquals(1, filasHistorial(id), "el mismo precio no abre un período");

        jdbc.update("UPDATE productos SET precio = 3.50 WHERE id = ?", id);
        assertEquals(2, filasHistorial(id));
        assertEquals(0, new BigDecimal("3.50").compareTo(jdbc.queryForObject(
                "SELECT precio FROM precios_producto_historial WHERE producto_id = ? ORDER BY vigente_desde DESC, id DESC LIMIT 1",
                BigDecimal.class, id)));
        assertEquals(0, new BigDecimal("3.00").compareTo(jdbc.queryForObject(
                "SELECT precio FROM precios_producto_historial WHERE producto_id = ? ORDER BY vigente_desde, id LIMIT 1",
                BigDecimal.class, id)), "el período anterior se conserva");
    }

    private int filasHistorial(int productoId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM precios_producto_historial WHERE producto_id = ?", Integer.class, productoId);
    }

    // ================================================================ RG-03

    @Test
    @DisplayName("RG-03 al 01/03/2031: existencia y costo reconstruidos desde el kardex, valor exacto y estados")
    void rg03AlCorte() throws Exception {
        JsonNode r = verJson("/reportes/RG-03?corte=2031-03-01");
        assertEquals("RG-03", r.get("codigo").asText());
        // Ordenado por valor: Harina 48, Azúcar 30, luego los de valor cero por nombre. Levadura (inactiva, sin existencia) no sale.
        assertEquals(List.of("Harina RG", "Azúcar RG", "Aceite RG", "Sal RG"), columna(r, "insumo"));

        JsonNode harina = fila(r, "insumo", "Harina RG");
        assertEquals("kg", harina.get("unidad").asText());
        assertDinero("80", harina.get("existencia"));          // 120 actuales - 40 que entraron el 10/03; Norte: 10 - 10
        assertDinero("50", harina.get("stockMinimo"));
        assertDinero("0.60", harina.get("costoUnitario"));
        assertDinero("48.00", harina.get("valor"));
        assertEquals("2031-02-20", harina.get("ultimoMovimiento").asText());
        assertEquals(9, harina.get("diasSinMovimiento").asInt());
        assertEquals("Normal", harina.get("estado").asText());

        JsonNode azucar = fila(r, "insumo", "Azúcar RG");
        assertDinero("15", azucar.get("existencia"));
        assertDinero("2.00", azucar.get("costoUnitario"));
        assertDinero("30.00", azucar.get("valor"));
        assertEquals(55, azucar.get("diasSinMovimiento").asInt());
        assertEquals("Bajo el mínimo y sin movimiento", azucar.get("estado").asText());

        // Sal: existencia de apertura sin kardex. Hay capital (aunque sin costo registrado) y nunca se movió.
        JsonNode sal = fila(r, "insumo", "Sal RG");
        assertDinero("5", sal.get("existencia"));
        assertDinero("0.00", sal.get("valor"));
        assertTrue(sal.get("ultimoMovimiento").isNull());
        assertTrue(sal.get("diasSinMovimiento").isNull());
        assertEquals("Sin movimiento", sal.get("estado").asText());

        // Aceite: sin inventario; sin existencia no hay capital inmovilizado, solo está bajo el mínimo.
        JsonNode aceite = fila(r, "insumo", "Aceite RG");
        assertDinero("0", aceite.get("existencia"));
        assertEquals("Bajo el mínimo", aceite.get("estado").asText());

        assertEquals("Totales", r.get("totales").get("insumo").asText());
        assertDinero("78.00", r.get("totales").get("valor"));
    }

    @Test
    @DisplayName("RG-03 al 15/04/2031: el costo promedio y los días sin movimiento avanzan con la fecha de corte")
    void rg03OtraFecha() throws Exception {
        JsonNode r = verJson("/reportes/RG-03?corte=2031-04-15");
        JsonNode harina = fila(r, "insumo", "Harina RG");
        assertDinero("130", harina.get("existencia"));          // 120 (PRI) + 10 (NOR)
        // valor = 120 x 0.7333 + 10 x 0.80 = 87.996 + 8.00 = 95.996 -> 96.00; costo = 95.996 / 130 = 0.7384
        assertDinero("96.00", harina.get("valor"));
        assertDinero("0.7384", harina.get("costoUnitario")); // 4 decimales: el costo de un insumo barato no se pierde
        assertEquals("2031-03-10", harina.get("ultimoMovimiento").asText());
        assertEquals(36, harina.get("diasSinMovimiento").asInt());
        assertEquals("Sin movimiento", harina.get("estado").asText());
        assertDinero("30.00", fila(r, "insumo", "Azúcar RG").get("valor"));
        assertDinero("126.00", r.get("totales").get("valor"));

        // Con 40 días de tolerancia la harina (36 días) ya no se considera detenida; el azúcar (100) sí.
        JsonNode tolerante = verJson("/reportes/RG-03?corte=2031-04-15&diasSinMovimiento=40");
        assertEquals("Normal", fila(tolerante, "insumo", "Harina RG").get("estado").asText());
        assertEquals("Bajo el mínimo y sin movimiento", fila(tolerante, "insumo", "Azúcar RG").get("estado").asText());
        // En el límite exacto (36 días) todavía no pasa "más de N días".
        assertEquals("Normal", fila(verJson("/reportes/RG-03?corte=2031-04-15&diasSinMovimiento=36"), "insumo", "Harina RG")
                .get("estado").asText());
        assertEquals("Sin movimiento", fila(verJson("/reportes/RG-03?corte=2031-04-15&diasSinMovimiento=35"), "insumo", "Harina RG")
                .get("estado").asText());
    }

    @Test
    @DisplayName("RG-03: filtro por sucursal, fecha anterior a todo movimiento y validación del entero")
    void rg03SucursalYBordes() throws Exception {
        JsonNode soloNorte = verJson("/reportes/RG-03?corte=2031-04-15&sucursalId=" + norte.getId());
        JsonNode harina = fila(soloNorte, "insumo", "Harina RG");
        assertDinero("10", harina.get("existencia"));
        assertDinero("8.00", harina.get("valor"));
        assertDinero("0.80", harina.get("costoUnitario"));
        assertEquals(41, harina.get("diasSinMovimiento").asInt());
        assertEquals("Bajo el mínimo y sin movimiento", harina.get("estado").asText());
        assertDinero("0", fila(soloNorte, "insumo", "Azúcar RG").get("existencia"));
        assertDinero("8.00", soloNorte.get("totales").get("valor"));

        JsonNode principalSolo = verJson("/reportes/RG-03?corte=2031-04-15&sucursalId=" + principal.getId());
        assertDinero("120", fila(principalSolo, "insumo", "Harina RG").get("existencia"));
        assertDinero("118.00", principalSolo.get("totales").get("valor"));   // 87.996 -> 88.00 + 30.00

        // Antes de cualquier movimiento no había nada en bodega.
        JsonNode antes = verJson("/reportes/RG-03?corte=2030-12-31");
        assertDinero("0", fila(antes, "insumo", "Harina RG").get("existencia"));
        assertDinero("0.00", antes.get("totales").get("valor"));
        assertTrue(fila(antes, "insumo", "Harina RG").get("ultimoMovimiento").isNull());

        mvc.perform(get("/reportes/RG-03?diasSinMovimiento=0").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.diasSinMovimiento").exists());
        mvc.perform(get("/reportes/RG-03?diasSinMovimiento=abc").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/reportes/RG-03?sucursalId=99999").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest());
    }

    // ================================================================ RG-04

    @Test
    @DisplayName("RG-04 todas las cuentas: solo clientes, pedidos entregados y monto exactos, método y fecha de registro")
    void rg04Directorio() throws Exception {
        JsonNode r = verJson("/reportes/RG-04");
        assertEquals("RG-04", r.get("codigo").asText());
        assertEquals(List.of("Beto Bloqueado", "Carla Cliente", "Diana Inactiva", "Edgar Expirado"), columna(r, "nombre"));

        JsonNode carla = fila(r, "nombre", "Carla Cliente");
        assertEquals("carla@rg04.test", carla.get("correo").asText());
        assertEquals("7000-0001", carla.get("telefono").asText());
        assertEquals("2031-01-15", carla.get("fechaRegistro").asText());
        assertEquals("Activa", carla.get("estado").asText());
        assertEquals("Google", carla.get("metodoRegistro").asText());
        assertEquals(2, carla.get("pedidosEntregados").asInt());          // el pendiente, el cancelado y el de mostrador no cuentan
        assertDinero("65.50", carla.get("montoComprado"));
        assertEquals("2031-03-10", carla.get("ultimoPedido").asText());

        JsonNode beto = fila(r, "nombre", "Beto Bloqueado");
        assertEquals("Bloqueada", beto.get("estado").asText());
        assertEquals("Correo y contraseña", beto.get("metodoRegistro").asText());
        assertTrue(beto.get("telefono").isNull());
        assertEquals(1, beto.get("pedidosEntregados").asInt());
        assertDinero("10.00", beto.get("montoComprado"));

        JsonNode diana = fila(r, "nombre", "Diana Inactiva");
        assertEquals("Inactiva", diana.get("estado").asText());
        assertEquals("Sin dato", diana.get("metodoRegistro").asText());
        assertTrue(diana.get("fechaRegistro").isNull());
        assertEquals(0, diana.get("pedidosEntregados").asInt());
        assertDinero("0.00", diana.get("montoComprado"));
        assertTrue(diana.get("ultimoPedido").isNull());

        // El bloqueo ya venció: la cuenta está activa.
        assertEquals("Activa", fila(r, "nombre", "Edgar Expirado").get("estado").asText());

        JsonNode t = r.get("totales");
        assertEquals("Totales: 4 clientes", t.get("nombre").asText());
        assertEquals(3, t.get("pedidosEntregados").asInt());
        assertDinero("75.50", t.get("montoComprado"));
    }

    @Test
    @DisplayName("RG-04 filtra por estado de la cuenta y nunca expone contraseñas ni datos de acceso")
    void rg04EstadoYSeguridad() throws Exception {
        JsonNode activas = verJson("/reportes/RG-04?estado=ACTIVA");
        assertEquals(List.of("Carla Cliente", "Edgar Expirado"), columna(activas, "nombre"));
        assertEquals("Totales: 2 clientes", activas.get("totales").get("nombre").asText());
        assertDinero("65.50", activas.get("totales").get("montoComprado"));

        JsonNode bloqueadas = verJson("/reportes/RG-04?estado=BLOQUEADA");
        assertEquals(List.of("Beto Bloqueado"), columna(bloqueadas, "nombre"));
        assertEquals("Totales: 1 cliente", bloqueadas.get("totales").get("nombre").asText());
        assertDinero("10.00", bloqueadas.get("totales").get("montoComprado"));

        JsonNode inactivas = verJson("/reportes/RG-04?estado=INACTIVA");
        assertEquals(List.of("Diana Inactiva"), columna(inactivas, "nombre"));
        assertEquals(0, inactivas.get("totales").get("pedidosEntregados").asInt());
        assertDinero("0", inactivas.get("totales").get("montoComprado"));

        mvc.perform(get("/reportes/RG-04?estado=OTRA").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.estado").exists());

        // Ni la contraseña (o su hash) ni nada de acceso viaja en ninguna salida.
        String pantalla = verJson("/reportes/RG-04").toString();
        assertFalse(pantalla.contains("SECRETO-HASH-123"));
        assertFalse(pantalla.toLowerCase().contains("password"));
        assertFalse(pantalla.toLowerCase().contains("contrasena\":"));
        String pdf = PdfReporteExportadorTest.texto(bytes("/reportes/RG-04/pdf"));
        assertFalse(pdf.contains("SECRETO-HASH-123"));
        // El administrador y su pedido en línea no son parte del directorio de clientes.
        assertFalse(pantalla.contains("ana.gerente@generales.test"));
        assertFalse(pdf.contains("ana.gerente@generales.test"));
    }

    @Test
    @DisplayName("RG-04 usa la misma definición de venta neta que el resto: el monto total coincide con la capa base")
    void rg04ConsistenteConLaCapaBase() throws Exception {
        BigDecimal base = jdbc.queryForObject("""
                SELECT COALESCE(SUM(v.total), 0) FROM ventas v
                JOIN usuarios u ON u.id = v.usuario_id JOIN roles r ON r.id = u.rol_id AND r.nombre = 'CLIENTE'
                WHERE v.tipo = 'EN_LINEA' AND v.estado = 'ENTREGADO'
                """, BigDecimal.class);
        assertDinero("75.50", json.valueToTree(base));
        JsonNode r = verJson("/reportes/RG-04");
        assertEquals(0, base.compareTo(r.get("totales").get("montoComprado").decimalValue()));
        // Y es lo mismo que RG-01 en línea sumando todas las cuentas (clientes + el administrador de la prueba).
        JsonNode rg01 = verJson("/reportes/RG-01?desde=2031-01-01&hasta=2031-12-31&canal=EN_LINEA");
        assertDinero("575.50", rg01.get("totales").get("total"));
    }

    // ================================================================ consistencia JSON = PDF = XLSX

    @Test
    @DisplayName("RG-02: el JSON, el PDF y el XLSX con los mismos parámetros traen las mismas cifras")
    void rg02Consistencia() throws Exception {
        verificarSalidas("RG-02", "?corte=2031-03-01&incluirInactivos=true", "RG-02_catalogo-precios_2031-03-01");
        verificarSalidas("RG-02", "?corte=2031-07-15", null);
    }

    @Test
    @DisplayName("RG-03: el JSON, el PDF y el XLSX con los mismos parámetros traen las mismas cifras")
    void rg03Consistencia() throws Exception {
        verificarSalidas("RG-03", "?corte=2031-04-15", "RG-03_inventario-materia-prima_2031-04-15");
        verificarSalidas("RG-03", "?corte=2031-03-01&sucursalId=" + principal.getId() + "&diasSinMovimiento=10", null);
    }

    @Test
    @DisplayName("RG-04: el JSON, el PDF y el XLSX con los mismos parámetros traen las mismas cifras")
    void rg04Consistencia() throws Exception {
        verificarSalidas("RG-04", "", "RG-04_directorio-clientes");
        verificarSalidas("RG-04", "?estado=ACTIVA", null);
    }

    private byte[] bytes(String ruta) throws Exception {
        return mvc.perform(get(ruta).accept(MediaType.ALL).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    private void verificarSalidas(String codigo, String consulta, String muestra) throws Exception {
        JsonNode pantalla = verJson("/reportes/" + codigo + consulta);
        byte[] pdf = bytes("/reportes/" + codigo + "/pdf" + consulta);
        byte[] xlsx = bytes("/reportes/" + codigo + "/xlsx" + consulta);

        if (muestra != null) {
            Files.createDirectories(MUESTRAS);
            Files.write(MUESTRAS.resolve(muestra + ".pdf"), pdf);
            Files.write(MUESTRAS.resolve(muestra + ".xlsx"), xlsx);
        }

        List<ColumnaReporte> columnas = new ArrayList<>();
        pantalla.get("columnas").forEach(c -> columnas.add(ColumnaReporte.de(
                c.get("clave").asText(), c.get("titulo").asText(), TipoColumna.valueOf(c.get("tipo").asText()))));
        List<JsonNode> filas = new ArrayList<>();
        pantalla.get("filas").forEach(filas::add);
        JsonNode totales = pantalla.get("totales");
        assertTrue(filas.size() > 0 || codigo.equals("RG-04"), "la consulta de prueba debe traer filas");

        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet hoja = libro.getSheetAt(0);
            int encabezado = hoja.getPaneInformation().getHorizontalSplitPosition() - 1;
            for (int i = 0; i < columnas.size(); i++) {
                assertEquals(columnas.get(i).titulo(), hoja.getRow(encabezado).getCell(i).getStringCellValue());
            }
            for (int i = 0; i < filas.size(); i++) {
                compararFilaXlsx(hoja.getRow(encabezado + 1 + i), columnas, filas.get(i));
            }
            compararFilaXlsx(hoja.getRow(encabezado + 1 + filas.size()), columnas, totales);
            assertEquals(encabezado + 2 + filas.size(), hoja.getLastRowNum() + 1, "sin filas de más");
        }

        String textoPdf = normalizar(PdfReporteExportadorTest.texto(pdf));
        for (JsonNode fila : filas) {
            verificarFilaPdf(textoPdf, columnas, fila);
        }
        verificarFilaPdf(textoPdf, columnas, totales);
        assertTrue(textoPdf.contains(codigo + " · " + pantalla.get("nombre").asText()), textoPdf);
        assertTrue(textoPdf.contains("Ana María Gerente"), textoPdf);
    }

    private static void compararFilaXlsx(Row fila, List<ColumnaReporte> columnas, JsonNode esperada) {
        for (int i = 0; i < columnas.size(); i++) {
            ColumnaReporte columna = columnas.get(i);
            JsonNode valor = esperada.get(columna.clave());
            var celda = fila.getCell(i);
            if (valor == null || valor.isNull()) {
                assertTrue(celda == null || celda.getCellType() == org.apache.poi.ss.usermodel.CellType.BLANK,
                        columna.clave() + " debía quedar vacía");
                continue;
            }
            switch (columna.tipo()) {
                case TEXTO -> assertEquals(valor.asText(), celda.getStringCellValue(), columna.clave());
                case ENTERO -> assertEquals(valor.asLong(), (long) celda.getNumericCellValue(), columna.clave());
                case FECHA -> assertEquals(LocalDate.parse(valor.asText()),
                        celda.getLocalDateTimeCellValue().toLocalDate(), columna.clave());
                default -> assertEquals(0, valor.decimalValue().compareTo(
                                BigDecimal.valueOf(celda.getNumericCellValue()).setScale(valor.decimalValue().scale(), RoundingMode.HALF_UP)),
                        columna.clave() + ": " + valor + " vs " + celda.getNumericCellValue());
            }
        }
    }

    /**
     * Cada valor de la fila aparece en el PDF formateado igual que en pantalla. Los textos largos se parten en varias
     * líneas dentro de su celda, así que se verifica palabra por palabra; números, montos y fechas, completos.
     */
    private static void verificarFilaPdf(String textoPdf, List<ColumnaReporte> columnas, JsonNode fila) {
        for (ColumnaReporte columna : columnas) {
            JsonNode valor = fila.get(columna.clave());
            if (valor == null || valor.isNull()) {
                continue;
            }
            Object objeto = switch (columna.tipo()) {
                case TEXTO -> valor.asText();
                case ENTERO -> valor.asLong();
                case FECHA -> LocalDate.parse(valor.asText());
                default -> valor.decimalValue();
            };
            String texto = FormateadorValores.formatear(columna.tipo(), objeto);
            if (columna.tipo() == TipoColumna.TEXTO) {
                for (String palabra : texto.split("\\s+")) {
                    assertTrue(textoPdf.contains(palabra), "Falta en el PDF «" + palabra + "» de " + columna.clave() + " | " + textoPdf);
                }
            } else {
                assertTrue(textoPdf.contains(texto), "Falta en el PDF " + columna.clave() + " = " + texto + " | " + textoPdf);
            }
        }
    }

    private static String normalizar(String texto) {
        return texto.replaceAll("\\s+", " ");
    }

    // ================================================================ autorización por contrato

    @Test
    @DisplayName("cada reporte responde 200 a sus roles y 403 a los demás, y el catálogo no lo ofrece a quien no puede")
    void autorizacion() throws Exception {
        record Caso(String codigo, List<String> permitidos, List<String> prohibidos) {
        }
        List<Caso> casos = List.of(
                new Caso("RG-02", List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION), List.of(Roles.BODEGUERO, Roles.DESPACHADOR)),
                new Caso("RG-03", List.of(Roles.ADMINISTRADOR, Roles.JEFE_PRODUCCION, Roles.BODEGUERO), List.of(Roles.DESPACHADOR)),
                new Caso("RG-04", List.of(Roles.ADMINISTRADOR), List.of(Roles.JEFE_PRODUCCION, Roles.BODEGUERO, Roles.DESPACHADOR)));

        for (Caso caso : casos) {
            for (String rol : caso.permitidos()) {
                for (String salida : List.of("", "/pdf", "/xlsx")) {
                    mvc.perform(get("/reportes/" + caso.codigo() + salida).accept(MediaType.ALL).with(como(rol)))
                            .andExpect(status().isOk());
                }
                mvc.perform(get("/reportes").with(como(rol)))
                        .andExpect(jsonPath("$[?(@.codigo=='" + caso.codigo() + "')]").isNotEmpty());
            }
            for (String rol : caso.prohibidos()) {
                for (String salida : List.of("", "/pdf", "/xlsx")) {
                    mvc.perform(get("/reportes/" + caso.codigo() + salida).accept(MediaType.ALL).with(como(rol)))
                            .andExpect(status().isForbidden());
                }
                mvc.perform(get("/reportes").with(como(rol)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$[?(@.codigo=='" + caso.codigo() + "')]").isEmpty());
            }
            // El cajero y el cliente no pasan ni de la ruta; sin sesión, 401.
            for (String rol : List.of(Roles.CAJERO, Roles.CLIENTE)) {
                mvc.perform(get("/reportes/" + caso.codigo()).with(como(rol))).andExpect(status().isForbidden());
            }
            mvc.perform(get("/reportes/" + caso.codigo())).andExpect(status().isUnauthorized());
        }
    }

    @Test
    @DisplayName("el contrato de cada reporte trae sus parámetros, columnas y valores por defecto")
    void contrato() throws Exception {
        mvc.perform(get("/reportes").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo=='RG-02')].categoria").value("GENERAL"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-02')].parametros[0].tipo").value("FECHA"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-02')].parametros[0].clave").value("corte"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-02')].parametros[1].opciones[?(@.etiqueta=='Panes RG')].valor")
                        .value(String.valueOf(catPanes)))
                .andExpect(jsonPath("$[?(@.codigo=='RG-02')].parametros[2].tipo").value("BOOLEANO"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-03')].parametros[1].opciones[?(@.etiqueta=='Norte')].valor")
                        .value(String.valueOf(norte.getId())))
                .andExpect(jsonPath("$[?(@.codigo=='RG-03')].parametros[2].tipo").value("ENTERO"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-04')].parametros[0].opciones[0].valor").value("ACTIVA"));

        JsonNode metadatos = verJson("/reportes/RG-03").get("metadatos").get("parametros");
        assertEquals(LocalDate.now(java.time.ZoneId.of("America/El_Salvador"))
                .format(FormateadorValores.FECHA), metadatos.get(0).get("valor").asText());
        assertEquals("Todas", metadatos.get(1).get("valor").asText());
        assertEquals("30", metadatos.get(2).get("valor").asText());
        assertEquals("Todas", verJson("/reportes/RG-04").get("metadatos").get("parametros").get(0).get("valor").asText());
        assertNull(verJson("/reportes/RG-04").get("filas").get(0).get("password"));
    }
}
