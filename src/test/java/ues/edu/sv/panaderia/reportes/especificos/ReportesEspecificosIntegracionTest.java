package ues.edu.sv.panaderia.reportes.especificos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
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
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.reportes.FormateadorValores;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.FiltroVentas;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.ResumenVentas;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Los cuatro reportes específicos (HU-47) contra PostgreSQL real con un conjunto de datos conocido (año 2032, para
 * no chocar con nada). El reloj del negocio está fijo en 2032-05-20 12:00 (hora de El Salvador) para que los tiempos
 * de RE-03 sean exactos.
 *
 * <pre>
 * RE-01  marzo 2032 (productos: Baguette PAN_FRANCES, Concha PAN_DULCE, Pastel PASTELERIA, Bocadillo BOCADILLOS sin
 *        ventas, Refresco PAN_DULCE de reventa, Viejo inactivo)
 *   V1 02/03 MOSTRADOR COMPLETADA  Baguette 10 x 1.00 = 10.00 | Concha 20 x 0.50 = 10.00
 *   V2 03/03 MOSTRADOR COMPLETADA  Pastel 2 x 10.00 = 20.00 desc 2.00 | Baguette 5 = 5.00
 *   V3 04/03 EN_LINEA ENTREGADO    Concha 10 = 5.00 desc 0.50
 *   V4 05/03 MOSTRADOR ANULADA     Baguette 100 (no cuenta)        V5 05/03 EN_LINEA PENDIENTE  Pastel 5 (no cuenta)
 *   V6 10/03 MOSTRADOR COMPLETADA  Refresco 4 x 1.50 = 6.00        V7 20/03 fuera del rango      Baguette 1000
 * RE-02  abril 2032: ver {@link #produccion()}
 * RE-03  mayo 2032: siete pedidos en línea con historial (más uno fuera de rango y una venta de mostrador)
 * RE-04  junio 2032: promoción sobre la categoría Dulces; periodo 07/06 al 20/06 contra 24/05 al 06/06
 * </pre>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportesEspecificosIntegracionTest {

    private static final Path MUESTRAS = Path.of("D:/sigpan-wt/l-re/muestras");

    /** Reloj fijo: 2032-05-20 12:00 en El Salvador (UTC-6, sin horario de verano). */
    @TestConfiguration
    static class RelojFijoConfig {
        @Bean
        @Primary
        Clock relojDePruebas() {
            return Clock.fixed(Instant.parse("2032-05-20T18:00:00Z"), java.time.ZoneId.of("America/El_Salvador"));
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private SucursalRepository sucursalRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RolRepository rolRepository;
    @Autowired
    private ConsultasVentasBase consultasBase;

    private Usuario gerente;
    private Usuario clienteUno;
    private Usuario clienteDos;
    private int principal;

    private int catPanes;
    private int catDulces;
    private int baguette;
    private int concha;
    private int pastel;
    private int bocadillo;
    private int refresco;

    private int formulaBaguette;
    private int formulaPastel;
    private int promocionDulces;
    private int promocionBaguette;
    private int promocionTodos;

    @BeforeEach
    void datos() {
        Rol rolAdmin = rol(Roles.ADMINISTRADOR);
        Rol rolCliente = rol(Roles.CLIENTE);
        gerente = usuario("Ana María Gerente", "ana.gerente@especificos.test", rolAdmin);
        clienteUno = usuario("Cliente Uno", "uno@especificos.test", rolCliente);
        clienteDos = usuario("Cliente Dos", "dos@especificos.test", rolCliente);
        principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow().getId();

        catalogo();
        ventasPorEspecialidad();
        produccion();
        pedidos();
        promociones();
    }

    // ------------------------------------------------------------------ datos

    private Rol rol(String nombre) {
        return rolRepository.findByNombre(nombre).orElseGet(() -> rolRepository.save(Rol.builder().nombre(nombre).build()));
    }

    private Usuario usuario(String nombre, String email, Rol rol) {
        return usuarioRepository.saveAndFlush(Usuario.builder().nombre(nombre).email(email).password("x").rol(rol).build());
    }

    private int insertar(String sql, Object... argumentos) {
        return jdbc.queryForObject(sql + " RETURNING id", Integer.class, argumentos);
    }

    private static LocalDateTime t(String fecha) {
        return LocalDateTime.parse(fecha);
    }

    private int producto(int categoria, String codigo, String nombre, String precio, String especialidad,
                         String tipo, boolean activo) {
        return insertar("INSERT INTO productos (activo, nombre, precio, categoria_id, codigo, unidad_venta, especialidad, tipo) "
                + "VALUES (?, ?, ?, ?, ?, 'unidad', ?, ?)", activo, nombre, new BigDecimal(precio), categoria,
                codigo, especialidad, tipo);
    }

    /** Un movimiento de kardex de producto con su costo (el último es el costo promedio vigente). */
    private void costoProducto(int producto, String fecha, String costo) {
        int inventario = jdbc.query("SELECT id FROM inventario_producto WHERE producto_id = ? AND sucursal_id = ?",
                rs -> rs.next() ? rs.getInt(1) : 0, producto, principal);
        if (inventario == 0) {
            inventario = insertar("INSERT INTO inventario_producto (cantidad, fecha_actualizacion, producto_id, sucursal_id) "
                    + "VALUES (100, ?, ?, ?)", t(fecha), producto, principal);
        }
        jdbc.update("INSERT INTO movimientos_producto (cantidad, fecha, motivo, tipo, inventario_id, costo_inicial, costo_final, sucursal_id) "
                + "VALUES (1, ?, 'Producción', 'ENTRADA', ?, ?, ?, ?)", t(fecha), inventario, new BigDecimal(costo),
                new BigDecimal(costo), principal);
    }

    private int venta(String tipo, String estado, String fecha, Usuario cliente, String subtotal, String descuento) {
        BigDecimal sub = new BigDecimal(subtotal);
        BigDecimal desc = new BigDecimal(descuento);
        return insertar("INSERT INTO ventas (descuento, estado, fecha, subtotal, tipo, total, usuario_id, sucursal_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", desc, estado, t(fecha), sub, tipo, sub.subtract(desc),
                cliente == null ? null : cliente.getId(), principal);
    }

    private void linea(int venta, int producto, int cantidad, String precio, String descuento, String regla) {
        BigDecimal p = new BigDecimal(precio);
        jdbc.update("INSERT INTO venta_detalle (cantidad, descuento, precio, subtotal, producto_id, venta_id, regla_aplicada) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", cantidad, new BigDecimal(descuento), p,
                p.multiply(BigDecimal.valueOf(cantidad)), producto, venta, regla);
    }

    private void historial(int venta, String estado, String fecha) {
        jdbc.update("INSERT INTO pedido_estado (estado, fecha, venta_id) VALUES (?, ?, ?)", estado, t(fecha), venta);
    }

    private void catalogo() {
        catPanes = insertar("INSERT INTO categorias (nombre, activo) VALUES ('Panes 2032', true)");
        catDulces = insertar("INSERT INTO categorias (nombre, activo) VALUES ('Dulces 2032', true)");
        baguette = producto(catPanes, "RE-BAG", "Baguette", "1.00", "PAN_FRANCES", "ELABORADO", true);
        concha = producto(catDulces, "RE-CON", "Concha", "0.50", "PAN_DULCE", "ELABORADO", true);
        pastel = producto(catDulces, "RE-PAS", "Pastel", "10.00", "PASTELERIA", "ELABORADO", true);
        bocadillo = producto(catPanes, "RE-BOC", "Bocadillo", "2.00", "BOCADILLOS", "ELABORADO", true);
        refresco = producto(catDulces, "RE-REF", "Refresco", "1.50", "PAN_DULCE", "REVENTA", true);
        producto(catPanes, "RE-VIE", "Viejo", "1.00", "PAN_FRANCES", "ELABORADO", false);

        // Costo vigente = último movimiento del kardex. Baguette cambió de 0.30 a 0.40; Concha y Bocadillo sin costo.
        costoProducto(baguette, "2032-02-01T08:00", "0.30");
        costoProducto(baguette, "2032-02-15T08:00", "0.40");
        costoProducto(pastel, "2032-02-15T08:00", "6.00");
        costoProducto(refresco, "2032-02-15T08:00", "1.00");
    }

    private void ventasPorEspecialidad() {
        int v1 = venta("MOSTRADOR", "COMPLETADA", "2032-03-02T10:00", null, "20.00", "0.00");
        linea(v1, baguette, 10, "1.00", "0.00", null);
        linea(v1, concha, 20, "0.50", "0.00", null);
        int v2 = venta("MOSTRADOR", "COMPLETADA", "2032-03-03T15:30", null, "25.00", "2.00");
        linea(v2, pastel, 2, "10.00", "2.00", "COMBO:9");
        linea(v2, baguette, 5, "1.00", "0.00", null);
        int v3 = venta("EN_LINEA", "ENTREGADO", "2032-03-04T18:00", clienteUno, "5.00", "0.50");
        linea(v3, concha, 10, "0.50", "0.50", "ESCALA:3");
        int v4 = venta("MOSTRADOR", "ANULADA", "2032-03-05T09:00", null, "100.00", "0.00");
        linea(v4, baguette, 100, "1.00", "0.00", null);
        int v5 = venta("EN_LINEA", "PENDIENTE", "2032-03-05T10:00", clienteUno, "50.00", "0.00");
        linea(v5, pastel, 5, "10.00", "0.00", null);
        int v6 = venta("MOSTRADOR", "COMPLETADA", "2032-03-10T12:00", null, "6.00", "0.00");
        linea(v6, refresco, 4, "1.50", "0.00", null);
        int v7 = venta("MOSTRADOR", "COMPLETADA", "2032-03-20T12:00", null, "1000.00", "0.00");
        linea(v7, baguette, 1000, "1.00", "0.00", null);
    }

    private int materia(String nombre, String unidad) {
        return insertar("INSERT INTO materias_primas (activo, descripcion, nombre, stock_minimo, unidad_medida) "
                + "VALUES (true, ?, ?, 0, ?)", nombre, nombre, unidad);
    }

    private int inventarioMateria(int materia) {
        return insertar("INSERT INTO inventario_materia_prima (cantidad, fecha_actualizacion, materia_prima_id, sucursal_id) "
                + "VALUES (1000, ?, ?, ?)", t("2032-03-25T08:00"), materia, principal);
    }

    private void salida(int inventario, String fecha, String cantidad, String motivo, String costo) {
        jdbc.update("INSERT INTO movimientos_inventario (cantidad, fecha, motivo, tipo, inventario_id, costo_inicial, costo_final, sucursal_id) "
                + "VALUES (?, ?, ?, 'SALIDA', ?, ?, ?, ?)", new BigDecimal(cantidad), t(fecha), motivo, inventario,
                new BigDecimal(costo), new BigDecimal(costo), principal);
    }

    private int orden(int producto, int formula, int lotes, String estado, String fecha) {
        return insertar("INSERT INTO producciones (cantidad, estado, fecha, producto_id, formula_id, fecha_planificada, sucursal_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", lotes, estado, t(fecha), producto, formula,
                java.sql.Date.valueOf(t(fecha).toLocalDate()), principal);
    }

    private int harina;
    private int sal;
    private int levadura;
    private int invHarina;
    private int invSal;
    private int invLevadura;

    /**
     * Fórmula del Baguette: rinde 10, merma 10 %, 1.000 kg de harina y 0.250 kg de sal por lote. Fórmula del Pastel:
     * rinde 1, merma 0 %, 2.000 kg de harina. Costos constantes: harina 0.80, sal 1.20, levadura 2.00.
     * <pre>
     *  orden  fórmula   lotes  estado     cierre        salidas reales
     *  PR1    Baguette  3      TERMINADO  05/04 08:00    harina 3.300, sal 0.900
     *  PR2    Baguette  1      TERMINADO  20/04 09:00    harina 1.250, sal 0.275
     *  PR3    Pastel    1      TERMINADO  10/04 10:00    harina 1.800, levadura 0.050 (no está en la fórmula)
     *  PR4    Baguette  2      TERMINADO  02/05          fuera del periodo
     *  PR5    Baguette  1      CANCELADO / PR6 PENDIENTE (no consumieron nada)
     * </pre>
     * Más ruido que no debe contar: una salida manual de harina (merma de bodega) y una salida que cita una orden que
     * no existe.
     */
    private void produccion() {
        harina = materia("Harina", "kg");
        sal = materia("Sal", "kg");
        levadura = materia("Levadura", "kg");
        invHarina = inventarioMateria(harina);
        invSal = inventarioMateria(sal);
        invLevadura = inventarioMateria(levadura);

        formulaBaguette = insertar("INSERT INTO formulas (activo, cantidad_producida, descripcion, nombre, producto_id, porcentaje_merma) "
                + "VALUES (true, 10, 'Baguette clásica', 'Fórmula base', ?, 10.00)", baguette);
        jdbc.update("INSERT INTO formula_detalle (cantidad, formula_id, materia_prima_id, unidad_medida) VALUES (1.000, ?, ?, 'kg')",
                formulaBaguette, harina);
        jdbc.update("INSERT INTO formula_detalle (cantidad, formula_id, materia_prima_id, unidad_medida) VALUES (0.250, ?, ?, 'kg')",
                formulaBaguette, sal);
        formulaPastel = insertar("INSERT INTO formulas (activo, cantidad_producida, descripcion, nombre, producto_id, porcentaje_merma) "
                + "VALUES (true, 1, 'Pastel de vainilla', 'Pastel clásico', ?, 0.00)", pastel);
        jdbc.update("INSERT INTO formula_detalle (cantidad, formula_id, materia_prima_id, unidad_medida) VALUES (2.000, ?, ?, 'kg')",
                formulaPastel, harina);

        int pr1 = orden(baguette, formulaBaguette, 3, "TERMINADO", "2032-04-04T07:00");
        salida(invHarina, "2032-04-05T08:00", "3.300", "Produccion #" + pr1 + " de Baguette", "0.80");
        salida(invSal, "2032-04-05T08:00", "0.900", "Produccion #" + pr1 + " de Baguette", "1.20");
        int pr2 = orden(baguette, formulaBaguette, 1, "TERMINADO", "2032-04-19T07:00");
        salida(invHarina, "2032-04-20T09:00", "1.250", "Produccion #" + pr2 + " de Baguette", "0.80");
        salida(invSal, "2032-04-20T09:00", "0.275", "Produccion #" + pr2 + " de Baguette", "1.20");
        int pr3 = orden(pastel, formulaPastel, 1, "TERMINADO", "2032-04-09T07:00");
        salida(invHarina, "2032-04-10T10:00", "1.800", "Produccion #" + pr3 + " de Pastel", "0.80");
        salida(invLevadura, "2032-04-10T10:00", "0.050", "Produccion #" + pr3 + " de Pastel", "2.00");
        int pr4 = orden(baguette, formulaBaguette, 2, "TERMINADO", "2032-05-01T07:00");
        salida(invHarina, "2032-05-02T08:00", "2.200", "Produccion #" + pr4 + " de Baguette", "0.80");
        orden(baguette, formulaBaguette, 1, "CANCELADO", "2032-04-12T07:00");
        orden(baguette, formulaBaguette, 1, "PENDIENTE", "2032-04-13T07:00");

        salida(invHarina, "2032-04-15T08:00", "5.000", "Merma por humedad", "0.80");
        salida(invHarina, "2032-04-15T09:00", "7.000", "Produccion #999999 de Fantasma", "0.80");
    }

    /**
     * Pedidos en línea de mayo (ahora = 20/05 12:00):
     * <pre>
     *  O1 PENDIENTE       20/05 06:00  Cliente Uno   10.00  → 6 h en el estado
     *  O2 EN_PREPARACION  18/05 12:00  Cliente Uno   20.00  → desde 19/05 00:00 = 36 h
     *  O3 LISTO           10/05 08:00  Cliente Dos   30.00  → desde 11/05 10:00 = 218 h
     *  O4 ENTREGADO       05/05 08:00  Cliente Dos   40.00  → ciclo hasta 06/05 08:00 = 24 h
     *  O5 ENTREGADO       07/05 10:00  Cliente Uno   50.00  → ciclo hasta 07/05 13:30 = 3.5 h
     *  O6 CANCELADO       08/05 09:00  Cliente Dos   60.00
     *  O7 PENDIENTE       12/05 10:00  sin cuenta     5.00  → 194 h
     * </pre>
     */
    private int o1;
    private int o2;
    private int o3;
    private int o4;
    private int o5;
    private int o6;
    private int o7;

    private void pedidos() {
        o1 = venta("EN_LINEA", "PENDIENTE", "2032-05-20T06:00", clienteUno, "10.00", "0.00");
        historial(o1, "PENDIENTE", "2032-05-20T06:00");
        o2 = venta("EN_LINEA", "EN_PREPARACION", "2032-05-18T12:00", clienteUno, "20.00", "0.00");
        historial(o2, "PENDIENTE", "2032-05-18T12:00");
        historial(o2, "EN_PREPARACION", "2032-05-19T00:00");
        o3 = venta("EN_LINEA", "LISTO", "2032-05-10T08:00", clienteDos, "30.00", "0.00");
        historial(o3, "PENDIENTE", "2032-05-10T08:00");
        historial(o3, "EN_PREPARACION", "2032-05-10T10:00");
        historial(o3, "LISTO", "2032-05-11T10:00");
        o4 = venta("EN_LINEA", "ENTREGADO", "2032-05-05T08:00", clienteDos, "40.00", "0.00");
        historial(o4, "PENDIENTE", "2032-05-05T08:00");
        historial(o4, "EN_PREPARACION", "2032-05-05T09:00");
        historial(o4, "LISTO", "2032-05-05T12:00");
        historial(o4, "ENTREGADO", "2032-05-06T08:00");
        o5 = venta("EN_LINEA", "ENTREGADO", "2032-05-07T10:00", clienteUno, "50.00", "0.00");
        historial(o5, "PENDIENTE", "2032-05-07T10:00");
        historial(o5, "ENTREGADO", "2032-05-07T13:30");
        o6 = venta("EN_LINEA", "CANCELADO", "2032-05-08T09:00", clienteDos, "60.00", "0.00");
        historial(o6, "PENDIENTE", "2032-05-08T09:00");
        historial(o6, "CANCELADO", "2032-05-08T10:00");
        o7 = venta("EN_LINEA", "PENDIENTE", "2032-05-12T10:00", null, "5.00", "0.00");
        historial(o7, "PENDIENTE", "2032-05-12T10:00");
        // Fuera del rango de mayo y una venta de mostrador: no son pedidos del periodo.
        int fuera = venta("EN_LINEA", "PENDIENTE", "2032-04-30T23:59", clienteUno, "99.00", "0.00");
        historial(fuera, "PENDIENTE", "2032-04-30T23:59");
        venta("MOSTRADOR", "COMPLETADA", "2032-05-15T10:00", null, "77.00", "0.00");
    }

    private int promocion(String nombre, String alcance) {
        return insertar("INSERT INTO promociones (activo, fecha_fin, fecha_inicio, nombre, tipo, valor, alcance) "
                + "VALUES (true, '2032-12-31', '2032-01-01', ?, 'PORCENTAJE', 10.00, ?)", nombre, alcance);
    }

    /**
     * Promoción "Dulces" (categoría Dulces: Concha, Pastel y Refresco). Periodo 07/06 al 20/06; anterior 24/05 al 06/06.
     * <pre>
     *  S1 08/06 mostrador   Concha 10 (5.00, desc 1.00, PROMOCION) | Baguette 5 (fuera de la categoría)
     *  S2 09/06 mostrador   Concha 4 (2.00, sin regla)
     *  S3 15/06 en línea ENTREGADO  Pastel 3 (30.00, desc 3.00, PROMOCION)
     *  S4 16/06 mostrador   Concha 2 (1.00, desc 0.25, COMBO:9: otra regla)
     *  S5 10/06 ANULADA Concha 50 | S6 17/06 en línea PENDIENTE Pastel 9 (no cuentan)
     *  anterior: S7 26/05 Concha 6 (3.00) + Pastel 1 (10.00); S8 02/06 Concha 5 (2.50); S9 20/05 Concha 99 (antes de todo)
     * </pre>
     */
    private void promociones() {
        promocionDulces = promocion("Dulces del mes", "CATEGORIAS");
        jdbc.update("INSERT INTO promocion_categoria (promocion_id, categoria_id) VALUES (?, ?)", promocionDulces, catDulces);
        promocionBaguette = promocion("Baguette fresco", "PRODUCTOS");
        jdbc.update("INSERT INTO promocion_producto (producto_id, promocion_id) VALUES (?, ?)", baguette, promocionBaguette);
        promocionTodos = promocion("Todo el local", "TODOS");

        String regla = "PROMOCION:" + promocionDulces;
        int s1 = venta("MOSTRADOR", "COMPLETADA", "2032-06-08T10:00", null, "10.00", "1.00");
        linea(s1, concha, 10, "0.50", "1.00", regla);
        linea(s1, baguette, 5, "1.00", "0.00", null);
        int s2 = venta("MOSTRADOR", "COMPLETADA", "2032-06-09T10:00", null, "2.00", "0.00");
        linea(s2, concha, 4, "0.50", "0.00", null);
        int s3 = venta("EN_LINEA", "ENTREGADO", "2032-06-15T10:00", clienteUno, "30.00", "3.00");
        linea(s3, pastel, 3, "10.00", "3.00", regla);
        int s4 = venta("MOSTRADOR", "COMPLETADA", "2032-06-16T10:00", null, "1.00", "0.25");
        linea(s4, concha, 2, "0.50", "0.25", "COMBO:9");
        int s5 = venta("MOSTRADOR", "ANULADA", "2032-06-10T10:00", null, "25.00", "0.00");
        linea(s5, concha, 50, "0.50", "0.00", regla);
        int s6 = venta("EN_LINEA", "PENDIENTE", "2032-06-17T10:00", clienteUno, "90.00", "0.00");
        linea(s6, pastel, 9, "10.00", "0.00", null);
        int s7 = venta("MOSTRADOR", "COMPLETADA", "2032-05-26T10:00", null, "13.00", "0.00");
        linea(s7, concha, 6, "0.50", "0.00", null);
        linea(s7, pastel, 1, "10.00", "0.00", null);
        int s8 = venta("MOSTRADOR", "COMPLETADA", "2032-06-02T10:00", null, "2.50", "0.00");
        linea(s8, concha, 5, "0.50", "0.00", null);
        int s9 = venta("MOSTRADOR", "COMPLETADA", "2032-05-20T10:00", null, "49.50", "0.00");
        linea(s9, concha, 99, "0.50", "0.00", null);
    }

    // ------------------------------------------------------------------ utilidades

    private RequestPostProcessor como(String rol) {
        return jwt().jwt(token -> token.subject(String.valueOf(gerente.getId())).claim(SeguridadConfig.CLAIM_ROL, rol))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private JsonNode verJson(String url) throws Exception {
        MvcResult resultado = mvc.perform(get(url).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(resultado.getResponse().getContentAsString());
    }

    private static void assertNumero(String esperado, JsonNode valor) {
        assertTrue(valor != null && !valor.isNull(), "esperado " + esperado + " pero no hay valor");
        assertEquals(0, new BigDecimal(esperado).compareTo(valor.decimalValue()),
                "esperado " + esperado + " pero fue " + valor);
    }

    private static void assertVacio(JsonNode valor) {
        assertTrue(valor == null || valor.isNull(), "esperado vacío pero fue " + valor);
    }

    /** El resumen de estados une cada estado con su cantidad con espacio duro: el PDF solo lo parte entre estados. */
    private static String resumenEstados(String... pares) {
        List<String> duros = new ArrayList<>();
        for (String par : pares) {
            duros.add(par.replace(' ', '\u00A0'));
        }
        return String.join(" · ", duros);
    }

    private static void assertTexto(String esperado, JsonNode valor) {
        assertEquals(esperado, valor.asText());
    }

    // ------------------------------------------------------------------ RE-01

    private static final String RE01 = "/reportes/RE-01?desde=2032-03-01&hasta=2032-03-14";

    @Test
    @DisplayName("RE-01: cifras exactas por producto y especialidad, sin anuladas ni pedidos sin entregar, con margen donde hay costo")
    void re01CifrasExactas() throws Exception {
        JsonNode r = verJson(RE01);
        JsonNode f = r.get("filas");
        assertEquals("RE-01", r.get("codigo").asText());
        assertEquals(5, f.size());

        assertTexto("Pan dulce", f.get(0).get("especialidad"));
        assertTexto("Concha", f.get(0).get("producto"));
        assertEquals(30, f.get(0).get("unidades").asInt());
        assertNumero("14.50", f.get(0).get("ventaNeta"));
        assertNumero("27.10", f.get(0).get("participacion"));
        assertNumero("38.32", f.get(0).get("participacionEspecialidad"));
        assertNumero("0.50", f.get(0).get("descuentos"));
        assertVacio(f.get(0).get("margen")); // sin costo registrado: no se inventa

        assertTexto("Pan dulce", f.get(1).get("especialidad"));
        assertTexto("Refresco", f.get(1).get("producto"));
        assertEquals(4, f.get(1).get("unidades").asInt());
        assertNumero("6.00", f.get(1).get("ventaNeta"));
        assertNumero("11.21", f.get(1).get("participacion"));
        assertNumero("2.00", f.get(1).get("margen")); // 6.00 - 4 x 1.00

        assertTexto("Pastelería", f.get(2).get("especialidad"));
        assertTexto("Pastel", f.get(2).get("producto"));
        assertEquals(2, f.get(2).get("unidades").asInt());
        assertNumero("18.00", f.get(2).get("ventaNeta"));   // 20.00 - 2.00
        assertNumero("33.64", f.get(2).get("participacion"));
        assertNumero("2.00", f.get(2).get("descuentos"));
        assertNumero("6.00", f.get(2).get("margen"));        // 18.00 - 2 x 6.00

        assertTexto("Pan francés", f.get(3).get("especialidad"));
        assertTexto("Baguette", f.get(3).get("producto"));
        assertEquals(15, f.get(3).get("unidades").asInt());  // 10 + 5; las 100 anuladas y las 1000 de otro mes no
        assertNumero("15.00", f.get(3).get("ventaNeta"));
        assertNumero("28.04", f.get(3).get("participacion"));
        assertNumero("9.00", f.get(3).get("margen"));        // costo vigente 0.40, no el 0.30 anterior

        // Elaborado activo sin ventas: aparece en cero (no justifica el horno). El inactivo y la reventa sin ventas no.
        assertTexto("Bocadillos", f.get(4).get("especialidad"));
        assertTexto("Bocadillo", f.get(4).get("producto"));
        assertEquals(0, f.get(4).get("unidades").asInt());
        assertNumero("0.00", f.get(4).get("ventaNeta"));
        assertNumero("0.00", f.get(4).get("participacion"));
        assertVacio(f.get(4).get("margen"));

        JsonNode t = r.get("totales");
        assertTexto("Totales", t.get("especialidad"));
        assertEquals(51, t.get("unidades").asInt());
        assertNumero("53.50", t.get("ventaNeta"));
        assertNumero("100.00", t.get("participacion"));
        assertNumero("2.50", t.get("descuentos"));
        assertNumero("17.00", t.get("margen"));
    }

    @Test
    @DisplayName("RE-01: la venta neta suma lo mismo que la capa base de ventas (subtotal - descuento) del mismo periodo y canal")
    void re01ConsistenteConLaBase() throws Exception {
        LocalDate desde = LocalDate.parse("2032-03-01");
        LocalDate hasta = LocalDate.parse("2032-03-14");
        for (String canal : new String[]{null, "MOSTRADOR", "EN_LINEA"}) {
            ResumenVentas base = consultasBase.resumen(new FiltroVentas(desde, hasta, canal));
            JsonNode t = verJson(RE01 + (canal == null ? "" : "&canal=" + canal)).get("totales");
            assertEquals(0, base.subtotal().subtract(base.descuento()).compareTo(t.get("ventaNeta").decimalValue()),
                    "canal " + canal);
            assertEquals(0, base.descuento().compareTo(t.get("descuentos").decimalValue()), "canal " + canal);
        }
    }

    @Test
    @DisplayName("RE-01: filtro de especialidad (participación contra todo el negocio), de canal y rango vacío")
    void re01Filtros() throws Exception {
        JsonNode dulce = verJson(RE01 + "&especialidad=PAN_DULCE");
        assertEquals(2, dulce.get("filas").size());
        assertTexto("Concha", dulce.get("filas").get(0).get("producto"));
        assertTexto("Refresco", dulce.get("filas").get(1).get("producto"));
        assertEquals(34, dulce.get("totales").get("unidades").asInt());
        assertNumero("20.50", dulce.get("totales").get("ventaNeta"));
        assertNumero("38.32", dulce.get("totales").get("participacion")); // 20.50 de 53.50 del negocio
        assertNumero("2.00", dulce.get("totales").get("margen"));

        // Solo pedidos en línea entregados: la Concha del V3. Los demás elaborados activos, en cero.
        JsonNode enLinea = verJson(RE01 + "&canal=EN_LINEA");
        JsonNode f = enLinea.get("filas");
        assertEquals(4, f.size());
        assertTexto("Concha", f.get(0).get("producto"));
        assertEquals(10, f.get(0).get("unidades").asInt());
        assertNumero("4.50", f.get(0).get("ventaNeta"));
        assertNumero("100.00", f.get(0).get("participacion"));
        assertNumero("0.50", f.get(0).get("descuentos"));
        for (int i = 1; i < 4; i++) {
            assertEquals(0, f.get(i).get("unidades").asInt());
        }
        assertNumero("4.50", enLinea.get("totales").get("ventaNeta"));

        // Sin ventas en el rango: solo los elaborados activos en cero y totales en cero (sin dividir entre cero).
        JsonNode vacio = verJson("/reportes/RE-01?desde=2032-01-01&hasta=2032-01-10");
        assertEquals(4, vacio.get("filas").size());
        assertNumero("0.00", vacio.get("totales").get("ventaNeta"));
        assertNumero("0.00", vacio.get("totales").get("participacion"));
        assertEquals(0, vacio.get("totales").get("unidades").asInt());
    }

    @Test
    @DisplayName("RE-01: el contrato trae las especialidades del sistema como lista y 'Todas' sin elegir")
    void re01Contrato() throws Exception {
        mvc.perform(get("/reportes").with(como(Roles.ADMINISTRADOR)))
                .andExpect(jsonPath("$[?(@.codigo=='RE-01')].categoria").value("ESPECIFICO"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-01')].parametros[1].clave").value("especialidad"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-01')].parametros[1].textoSinFiltro").value("Todas"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-01')].parametros[1].opciones[1].valor").value("PAN_DULCE"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-01')].parametros[1].opciones[1].etiqueta").value("Pan dulce"));
        mvc.perform(get("/reportes/RE-01?desde=2032-03-01&hasta=2032-03-14&especialidad=PIZZA").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.especialidad").value(org.hamcrest.Matchers.containsString("no es válida")));
    }

    // ------------------------------------------------------------------ RE-02

    private static final String RE02 = "/reportes/RE-02?desde=2032-04-01&hasta=2032-04-30";

    @Test
    @DisplayName("RE-02: teórico con merma (redondeo hacia arriba) contra salidas reales por producción; desviación y su costo")
    void re02CifrasExactas() throws Exception {
        JsonNode r = verJson(RE02);
        JsonNode f = r.get("filas");
        assertEquals(4, f.size());

        // Baguette: PR1 (3 lotes) + PR2 (1 lote). Harina teórica 3.300 + 1.100, real 3.300 + 1.250.
        assertTexto("Baguette", f.get(0).get("producto"));
        assertTexto("Harina", f.get(0).get("insumo"));
        assertTexto("kg", f.get(0).get("unidad"));
        assertNumero("4.400", f.get(0).get("consumoTeorico"));
        assertNumero("4.550", f.get(0).get("consumoReal"));
        assertNumero("0.150", f.get(0).get("desviacion"));
        assertNumero("3.41", f.get(0).get("desviacionPorcentaje"));
        assertNumero("0.12", f.get(0).get("costoDesviacion"));

        // Sal teórica 0.825 + 0.275 = 1.100, real 0.900 + 0.275 = 1.175.
        assertTexto("Sal", f.get(1).get("insumo"));
        assertNumero("1.100", f.get(1).get("consumoTeorico"));
        assertNumero("1.175", f.get(1).get("consumoReal"));
        assertNumero("0.075", f.get(1).get("desviacion"));
        assertNumero("6.82", f.get(1).get("desviacionPorcentaje"));
        assertNumero("0.09", f.get(1).get("costoDesviacion"));

        // Pastel: usó menos harina que la fórmula y gastó levadura que la fórmula no tiene.
        assertTexto("Pastel", f.get(2).get("producto"));
        assertTexto("Harina", f.get(2).get("insumo"));
        assertNumero("2.000", f.get(2).get("consumoTeorico"));
        assertNumero("1.800", f.get(2).get("consumoReal"));
        assertNumero("-0.200", f.get(2).get("desviacion"));
        assertNumero("-10.00", f.get(2).get("desviacionPorcentaje"));
        assertNumero("-0.16", f.get(2).get("costoDesviacion"));

        assertTexto("Levadura", f.get(3).get("insumo"));
        assertNumero("0.000", f.get(3).get("consumoTeorico"));
        assertNumero("0.050", f.get(3).get("consumoReal"));
        assertNumero("0.050", f.get(3).get("desviacion"));
        assertVacio(f.get(3).get("desviacionPorcentaje")); // sin teórico no hay porcentaje
        assertNumero("0.10", f.get(3).get("costoDesviacion"));

        assertTexto("Totales", r.get("totales").get("producto"));
        assertNumero("0.15", r.get("totales").get("costoDesviacion"));
    }

    @Test
    @DisplayName("RE-02: el periodo se mide por el cierre de la orden; las canceladas, pendientes, salidas manuales y huérfanas no cuentan")
    void re02PeriodoYExclusiones() throws Exception {
        // 06/04 al 30/04: PR1 cerró el 05/04 y queda fuera.
        JsonNode r = verJson("/reportes/RE-02?desde=2032-04-06&hasta=2032-04-30");
        JsonNode f = r.get("filas");
        assertEquals(4, f.size());
        assertNumero("1.100", f.get(0).get("consumoTeorico"));
        assertNumero("1.250", f.get(0).get("consumoReal"));
        assertNumero("13.64", f.get(0).get("desviacionPorcentaje"));
        assertNumero("0.275", f.get(1).get("consumoTeorico"));
        assertNumero("0.275", f.get(1).get("consumoReal"));
        assertNumero("0.00", f.get(1).get("desviacionPorcentaje"));
        assertNumero("0.00", f.get(1).get("costoDesviacion"));
        assertNumero("0.06", r.get("totales").get("costoDesviacion"));

        // Mayo: solo PR4 (harina de 2 lotes, sal teórica sin salida real porque ese ruido no la registró).
        JsonNode mayo = verJson("/reportes/RE-02?desde=2032-05-01&hasta=2032-05-31");
        assertEquals(2, mayo.get("filas").size());
        assertTexto("Harina", mayo.get("filas").get(0).get("insumo"));
        assertNumero("2.200", mayo.get("filas").get(0).get("consumoTeorico"));
        assertNumero("2.200", mayo.get("filas").get(0).get("consumoReal"));
        assertTexto("Sal", mayo.get("filas").get(1).get("insumo"));
        assertNumero("0.550", mayo.get("filas").get(1).get("consumoTeorico"));
        assertNumero("0.000", mayo.get("filas").get(1).get("consumoReal"));
        assertNumero("-100.00", mayo.get("filas").get(1).get("desviacionPorcentaje"));

        // Sin producción en el rango.
        JsonNode vacio = verJson("/reportes/RE-02?desde=2031-01-01&hasta=2031-01-31");
        assertEquals(0, vacio.get("filas").size());
        assertNumero("0.00", vacio.get("totales").get("costoDesviacion"));
    }

    @Test
    @DisplayName("RE-02: el filtro de fórmula limita el reporte a ese producto; una orden terminada sin salidas se mide por su fecha")
    void re02FiltroYOrdenSinSalidas() throws Exception {
        JsonNode pastel = verJson(RE02 + "&formulaId=" + formulaPastel);
        assertEquals(2, pastel.get("filas").size());
        assertTexto("Pastel", pastel.get("filas").get(0).get("producto"));
        assertTexto("Pastel", pastel.get("filas").get(1).get("producto"));
        assertNumero("-0.06", pastel.get("totales").get("costoDesviacion"));

        // Orden terminada que nunca descargó insumos (datos heredados): se mide por la fecha de la orden y todo
        // el consumo teórico queda como faltante real, valorado al último costo del insumo.
        orden(baguette, formulaBaguette, 1, "TERMINADO", "2032-04-25T07:00");
        JsonNode sinSalidas = verJson("/reportes/RE-02?desde=2032-04-25&hasta=2032-04-25&formulaId=" + formulaBaguette);
        assertEquals(2, sinSalidas.get("filas").size());
        assertNumero("1.100", sinSalidas.get("filas").get(0).get("consumoTeorico"));
        assertNumero("0.000", sinSalidas.get("filas").get(0).get("consumoReal"));
        assertNumero("-1.100", sinSalidas.get("filas").get(0).get("desviacion"));
        assertNumero("-100.00", sinSalidas.get("filas").get(0).get("desviacionPorcentaje"));
        assertNumero("-0.88", sinSalidas.get("filas").get(0).get("costoDesviacion"));
        assertNumero("-0.33", sinSalidas.get("filas").get(1).get("costoDesviacion"));
    }

    @Test
    @DisplayName("RE-02: la lista del contrato trae producto y fórmula")
    void re02Contrato() throws Exception {
        mvc.perform(get("/reportes").with(como(Roles.JEFE_PRODUCCION)))
                .andExpect(jsonPath("$[?(@.codigo=='RE-02')].parametros[1].clave").value("formulaId"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-02')].parametros[1].opciones[?(@.valor=='" + formulaBaguette + "')].etiqueta")
                        .value("Baguette · Fórmula base"));
    }

    // ------------------------------------------------------------------ RE-03

    private static final String RE03 = "/reportes/RE-03?desde=2032-05-01&hasta=2032-05-31";

    @Test
    @DisplayName("RE-03: tiempos exactos desde el historial, pedidos en curso del más estancado al menos y totales por estado")
    void re03CifrasExactas() throws Exception {
        JsonNode r = verJson(RE03);
        JsonNode f = r.get("filas");
        assertEquals(7, f.size());

        // En curso, del más estancado al menos.
        assertTexto("#" + o3, f.get(0).get("pedido"));
        assertTexto("Cliente Dos", f.get(0).get("cliente"));
        assertTexto("10/05/2032 08:00", f.get(0).get("fecha"));
        assertTexto("Listo", f.get(0).get("estado"));
        assertNumero("218.00", f.get(0).get("horasEnEstado"));
        assertVacio(f.get(0).get("horasCiclo"));
        assertNumero("30.00", f.get(0).get("total"));

        assertTexto("#" + o7, f.get(1).get("pedido"));
        assertTexto("Sin cuenta", f.get(1).get("cliente"));
        assertTexto("Recibido", f.get(1).get("estado"));
        assertNumero("194.00", f.get(1).get("horasEnEstado"));

        assertTexto("#" + o2, f.get(2).get("pedido"));
        assertTexto("En producción", f.get(2).get("estado"));
        assertNumero("36.00", f.get(2).get("horasEnEstado"));

        assertTexto("#" + o1, f.get(3).get("pedido"));
        assertNumero("6.00", f.get(3).get("horasEnEstado"));

        // Cerrados (entregado y cancelado), del más reciente al más antiguo; sin horas en el estado.
        assertTexto("#" + o6, f.get(4).get("pedido"));
        assertTexto("Cancelado", f.get(4).get("estado"));
        assertVacio(f.get(4).get("horasEnEstado"));
        assertVacio(f.get(4).get("horasCiclo"));
        assertNumero("60.00", f.get(4).get("total"));

        assertTexto("#" + o5, f.get(5).get("pedido"));
        assertTexto("Entregado", f.get(5).get("estado"));
        assertVacio(f.get(5).get("horasEnEstado"));
        assertNumero("3.50", f.get(5).get("horasCiclo"));

        assertTexto("#" + o4, f.get(6).get("pedido"));
        assertNumero("24.00", f.get(6).get("horasCiclo"));

        JsonNode t = r.get("totales");
        assertTexto("Totales", t.get("pedido"));
        assertTexto("7 pedidos", t.get("cliente"));
        assertTexto(resumenEstados("Recibido 2", "Confirmado 0", "En producción 1", "Listo 1", "En ruta 0",
                "En espera de retiro 0", "Entregado 2", "Cancelado 1"), t.get("estado"));
        assertNumero("13.75", t.get("horasCiclo")); // (24 + 3.5) / 2
        assertNumero("155.00", t.get("total"));      // sin el cancelado de 60.00
    }

    @Test
    @DisplayName("RE-03: filtro por estado, rango de fechas y sin pedidos")
    void re03Filtros() throws Exception {
        JsonNode listos = verJson(RE03 + "&estado=LISTO");
        assertEquals(1, listos.get("filas").size());
        assertTexto("#" + o3, listos.get("filas").get(0).get("pedido"));
        assertTexto(resumenEstados("Recibido 0", "Confirmado 0", "En producción 0", "Listo 1", "En ruta 0",
                "En espera de retiro 0", "Entregado 0", "Cancelado 0"),
                listos.get("totales").get("estado"));
        assertTexto("1 pedido", listos.get("totales").get("cliente"));
        assertVacio(listos.get("totales").get("horasCiclo"));

        // Solo la primera semana de mayo: los dos entregados y el cancelado... (O4 05/05, O5 07/05, O6 08/05).
        JsonNode semana = verJson("/reportes/RE-03?desde=2032-05-05&hasta=2032-05-08");
        assertEquals(3, semana.get("filas").size());
        assertNumero("13.75", semana.get("totales").get("horasCiclo"));

        // El pedido del 30/04 23:59 no entra en mayo, pero sí en abril; la venta de mostrador nunca.
        JsonNode abril = verJson("/reportes/RE-03?desde=2032-04-01&hasta=2032-04-30");
        assertEquals(1, abril.get("filas").size());
        assertTexto("Recibido", abril.get("filas").get(0).get("estado"));

        JsonNode vacio = verJson("/reportes/RE-03?desde=2031-01-01&hasta=2031-01-31");
        assertEquals(0, vacio.get("filas").size());
        assertTexto("0 pedidos", vacio.get("totales").get("cliente"));
        assertNumero("0.00", vacio.get("totales").get("total"));
    }

    @Test
    @DisplayName("RE-03: el contrato ofrece los ocho estados del pedido")
    void re03Contrato() throws Exception {
        mvc.perform(get("/reportes").with(como(Roles.DESPACHADOR)))
                .andExpect(jsonPath("$[?(@.codigo=='RE-03')].parametros[1].clave").value("estado"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-03')].parametros[1].opciones.length()").value(8))
                .andExpect(jsonPath("$[?(@.codigo=='RE-03')].parametros[1].opciones[2].valor").value("EN_PREPARACION"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-03')].parametros[1].opciones[2].etiqueta").value("En producción"));
        mvc.perform(get(RE03 + "&estado=EXTRAVIADO").with(como(Roles.DESPACHADOR)))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ RE-04

    private String re04(int promocion, String agrupacion) {
        return "/reportes/RE-04?promocionId=" + promocion + "&desde=2032-06-07&hasta=2032-06-20&agrupacion=" + agrupacion;
    }

    @Test
    @DisplayName("RE-04 por semana: unidades con y sin promoción, descuento, venta y variación contra el periodo anterior")
    void re04PorSemana() throws Exception {
        JsonNode r = verJson(re04(promocionDulces, "SEMANA"));
        JsonNode f = r.get("filas");
        assertEquals(2, f.size());

        assertTexto("Semana 24: 07/06/2032 al 13/06/2032", f.get(0).get("periodo"));
        assertEquals(10, f.get(0).get("unidadesPromo").asInt());
        assertEquals(4, f.get(0).get("unidadesSinPromo").asInt());   // la Concha sin regla; el Baguette no está alcanzado
        assertNumero("5.00", f.get(0).get("ventasBrutas"));
        assertNumero("1.00", f.get(0).get("descuento"));
        assertNumero("4.00", f.get(0).get("ventaNetaPromo"));
        assertNumero("6.00", f.get(0).get("ventaAlcanzados"));       // 4.00 + 2.00
        assertEquals(7, f.get(0).get("unidadesAnterior").asInt());    // S7: 6 conchas + 1 pastel
        assertNumero("13.00", f.get(0).get("ventaAnterior"));
        assertEquals(7, f.get(0).get("variacionUnidades").asInt());
        assertNumero("100.00", f.get(0).get("variacionUnidadesPorcentaje"));
        assertNumero("-7.00", f.get(0).get("variacionVenta"));        // subió el volumen pero bajó la venta neta

        assertTexto("Semana 25: 14/06/2032 al 20/06/2032", f.get(1).get("periodo"));
        assertEquals(3, f.get(1).get("unidadesPromo").asInt());
        assertEquals(2, f.get(1).get("unidadesSinPromo").asInt());   // la Concha con otra regla (combo)
        assertNumero("30.00", f.get(1).get("ventasBrutas"));
        assertNumero("3.00", f.get(1).get("descuento"));
        assertNumero("27.00", f.get(1).get("ventaNetaPromo"));
        assertNumero("27.75", f.get(1).get("ventaAlcanzados"));
        assertEquals(5, f.get(1).get("unidadesAnterior").asInt());
        assertNumero("2.50", f.get(1).get("ventaAnterior"));
        assertEquals(0, f.get(1).get("variacionUnidades").asInt());
        assertNumero("0.00", f.get(1).get("variacionUnidadesPorcentaje"));
        assertNumero("25.25", f.get(1).get("variacionVenta"));

        JsonNode t = r.get("totales");
        assertTexto("Totales", t.get("periodo"));
        assertEquals(13, t.get("unidadesPromo").asInt());
        assertEquals(6, t.get("unidadesSinPromo").asInt());
        assertNumero("35.00", t.get("ventasBrutas"));
        assertNumero("4.00", t.get("descuento"));
        assertNumero("31.00", t.get("ventaNetaPromo"));
        assertNumero("33.75", t.get("ventaAlcanzados"));
        assertEquals(12, t.get("unidadesAnterior").asInt());
        assertNumero("15.50", t.get("ventaAnterior"));
        assertEquals(7, t.get("variacionUnidades").asInt());
        assertNumero("58.33", t.get("variacionUnidadesPorcentaje"));
        assertNumero("18.25", t.get("variacionVenta"));
    }

    @Test
    @DisplayName("RE-04 por día: cada día se compara con el mismo día del periodo anterior y la suma da los totales")
    void re04PorDia() throws Exception {
        JsonNode r = verJson(re04(promocionDulces, "DIA"));
        JsonNode f = r.get("filas");
        assertEquals(14, f.size());

        assertTexto("07/06/2032", f.get(0).get("periodo"));
        assertEquals(0, f.get(0).get("unidadesPromo").asInt());
        assertTexto("08/06/2032", f.get(1).get("periodo"));
        assertEquals(10, f.get(1).get("unidadesPromo").asInt());
        // 16/06 contra 02/06: dos conchas con otra regla contra cinco.
        assertTexto("16/06/2032", f.get(9).get("periodo"));
        assertEquals(2, f.get(9).get("unidadesSinPromo").asInt());
        assertEquals(5, f.get(9).get("unidadesAnterior").asInt());
        assertEquals(-3, f.get(9).get("variacionUnidades").asInt());
        assertNumero("-60.00", f.get(9).get("variacionUnidadesPorcentaje"));
        assertNumero("-1.75", f.get(9).get("variacionVenta"));        // 0.75 - 2.50
        // Un día sin ventas ni comparable no tiene porcentaje.
        assertVacio(f.get(0).get("variacionUnidadesPorcentaje"));

        JsonNode semana = verJson(re04(promocionDulces, "SEMANA")).get("totales");
        JsonNode t = r.get("totales");
        for (String clave : List.of("unidadesPromo", "unidadesSinPromo", "ventasBrutas", "descuento", "ventaNetaPromo",
                "ventaAlcanzados", "unidadesAnterior", "ventaAnterior", "variacionUnidades", "variacionVenta")) {
            assertEquals(0, semana.get(clave).decimalValue().compareTo(t.get(clave).decimalValue()), clave);
        }
        // Y las filas por día suman exactamente los totales.
        long unidades = 0;
        for (JsonNode fila : f) {
            unidades += fila.get("unidadesPromo").asLong() + fila.get("unidadesSinPromo").asLong();
        }
        assertEquals(19, unidades);
    }

    @Test
    @DisplayName("RE-04: el alcance de la promoción decide qué productos se comparan (categorías, productos o todos)")
    void re04Alcance() throws Exception {
        // PRODUCTOS (Baguette): solo el Baguette de S1 cuenta; nadie lo vendió con la regla de esta promoción.
        JsonNode baguetteTotales = verJson(re04(promocionBaguette, "SEMANA")).get("totales");
        assertEquals(0, baguetteTotales.get("unidadesPromo").asInt());
        assertEquals(5, baguetteTotales.get("unidadesSinPromo").asInt());
        assertNumero("0.00", baguetteTotales.get("descuento"));
        assertNumero("5.00", baguetteTotales.get("ventaAlcanzados"));
        assertEquals(0, baguetteTotales.get("unidadesAnterior").asInt());
        assertVacio(baguetteTotales.get("variacionUnidadesPorcentaje"));

        // TODOS: toda la venta neta del periodo, que debe coincidir con la capa base (subtotal - descuento).
        JsonNode todos = verJson(re04(promocionTodos, "SEMANA")).get("totales");
        ResumenVentas base = consultasBase.resumen(new FiltroVentas(
                LocalDate.parse("2032-06-07"), LocalDate.parse("2032-06-20"), null));
        assertEquals(0, base.subtotal().subtract(base.descuento()).compareTo(todos.get("ventaAlcanzados").decimalValue()));
        assertNumero("38.75", todos.get("ventaAlcanzados"));
        assertEquals(24, todos.get("unidadesSinPromo").asInt());
        assertEquals(12, todos.get("unidadesAnterior").asInt());
    }

    @Test
    @DisplayName("RE-04: la promoción es obligatoria y debe existir; la lista trae todas las promociones")
    void re04Contrato() throws Exception {
        mvc.perform(get("/reportes/RE-04?desde=2032-06-07&hasta=2032-06-20").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.promocionId").value("Promoción es obligatorio."));
        mvc.perform(get("/reportes/RE-04?promocionId=999999&desde=2032-06-07&hasta=2032-06-20").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.promocionId").value(org.hamcrest.Matchers.containsString("no es válida")));
        mvc.perform(get("/reportes").with(como(Roles.ADMINISTRADOR)))
                .andExpect(jsonPath("$[?(@.codigo=='RE-04')].parametros[0].clave").value("promocionId"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-04')].parametros[0].obligatorio").value(true))
                .andExpect(jsonPath("$[?(@.codigo=='RE-04')].parametros[0].opciones[?(@.valor=='" + promocionDulces + "')].etiqueta")
                        .value("Dulces del mes (01/01/2032 – 31/12/2032)"))
                .andExpect(jsonPath("$[?(@.codigo=='RE-04')].parametros[0].opciones.length()").value(3))
                .andExpect(jsonPath("$[?(@.codigo=='RE-04')].descripcion").value(org.hamcrest.Matchers.hasItem(
                        org.hamcrest.Matchers.containsString("solo se cedió margen"))));
    }

    // ------------------------------------------------------------------ consistencia JSON = PDF = XLSX

    @Test
    @DisplayName("RE-01: el JSON, el PDF y el XLSX traen las mismas cifras")
    void consistenciaRe01() throws Exception {
        verificarSalidas("RE-01", "?desde=2032-03-01&hasta=2032-03-14", "ventas-por-especialidad", "2032-03-01_2032-03-14");
        verificarSalidas("RE-01", "?desde=2032-03-01&hasta=2032-03-14&especialidad=PAN_DULCE", "ventas-por-especialidad", null);
    }

    @Test
    @DisplayName("RE-02: el JSON, el PDF y el XLSX traen las mismas cifras")
    void consistenciaRe02() throws Exception {
        verificarSalidas("RE-02", "?desde=2032-04-01&hasta=2032-04-30", "consumo-materia-prima", "2032-04-01_2032-04-30");
    }

    @Test
    @DisplayName("RE-03: el JSON, el PDF y el XLSX traen las mismas cifras")
    void consistenciaRe03() throws Exception {
        verificarSalidas("RE-03", "?desde=2032-05-01&hasta=2032-05-31", "pedidos-por-estado", "2032-05-01_2032-05-31");
    }

    @Test
    @DisplayName("RE-04: el JSON, el PDF y el XLSX traen las mismas cifras")
    void consistenciaRe04() throws Exception {
        verificarSalidas("RE-04", "?promocionId=" + promocionDulces + "&desde=2032-06-07&hasta=2032-06-20&agrupacion=SEMANA",
                "efectividad-promocion", "2032-06-07_2032-06-20");
        verificarSalidas("RE-04", "?promocionId=" + promocionDulces + "&desde=2032-06-07&hasta=2032-06-20&agrupacion=DIA",
                "efectividad-promocion", null);
    }

    /** Pide las tres salidas con los mismos parámetros y compara fila por fila y la de totales. */
    private void verificarSalidas(String codigo, String consulta, String slug, String muestraPeriodo) throws Exception {

        JsonNode pantalla = verJson("/reportes/" + codigo + consulta);
        MvcResult pdfRespuesta = mvc.perform(get("/reportes/" + codigo + "/pdf" + consulta).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        MvcResult xlsxRespuesta = mvc.perform(get("/reportes/" + codigo + "/xlsx" + consulta).with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk()).andReturn();
        assertEquals("application/pdf", pdfRespuesta.getResponse().getContentType());
        assertTrue(xlsxRespuesta.getResponse().getHeader("Content-Disposition").contains(codigo + "_" + slug + "_"),
                xlsxRespuesta.getResponse().getHeader("Content-Disposition"));

        byte[] pdf = pdfRespuesta.getResponse().getContentAsByteArray();
        byte[] xlsx = xlsxRespuesta.getResponse().getContentAsByteArray();
        if (muestraPeriodo != null) {
            Files.createDirectories(MUESTRAS);
            Files.write(MUESTRAS.resolve(codigo + "_" + slug + "_" + muestraPeriodo + ".pdf"), pdf);
            Files.write(MUESTRAS.resolve(codigo + "_" + slug + "_" + muestraPeriodo + ".xlsx"), xlsx);
        }

        List<ColumnaReporte> columnas = new ArrayList<>();
        pantalla.get("columnas").forEach(c -> columnas.add(ColumnaReporte.de(
                c.get("clave").asText(), c.get("titulo").asText(), TipoColumna.valueOf(c.get("tipo").asText()))));
        List<JsonNode> filas = new ArrayList<>();
        pantalla.get("filas").forEach(filas::add);
        JsonNode totales = pantalla.get("totales");
        assertTrue(filas.size() > 0, "el reporte de prueba debe traer filas");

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

        String textoPdf = normalizar(textoPdf(pdf));
        for (JsonNode fila : filas) {
            assertTrue(textoPdf.contains(normalizar(lineaDe(columnas, fila))),
                    "Falta en el PDF: " + lineaDe(columnas, fila) + "\n" + textoPdf);
        }
        assertTrue(textoPdf.contains(normalizar(lineaDe(columnas, totales))),
                "Falta en el PDF: " + lineaDe(columnas, totales) + "\n" + textoPdf);
        verificarSinCortes(textoPdf(pdf), columnas, filas, totales);
        assertTrue(textoPdf.contains(codigo + " · "), textoPdf);
        assertTrue(textoPdf.contains("Ana María Gerente"), textoPdf);
    }

    private static void compararFilaXlsx(Row fila, List<ColumnaReporte> columnas, JsonNode esperada) {
        for (int i = 0; i < columnas.size(); i++) {
            ColumnaReporte columna = columnas.get(i);
            JsonNode valor = esperada.get(columna.clave());
            if (valor == null || valor.isNull()) {
                assertEquals(CellType.BLANK, fila.getCell(i).getCellType(), columna.clave() + " debe estar vacía");
                continue;
            }
            switch (columna.tipo()) {
                case TEXTO -> assertEquals(valor.asText(), fila.getCell(i).getStringCellValue(), columna.clave());
                case ENTERO -> assertEquals(valor.asLong(), (long) fila.getCell(i).getNumericCellValue(), columna.clave());
                default -> assertEquals(valor.decimalValue().doubleValue(), fila.getCell(i).getNumericCellValue(), 1e-9,
                        columna.clave());
            }
        }
    }

    /** La fila tal como la formatea el PDF: valores separados por espacio (las celdas vacías no dejan texto). */
    private static String lineaDe(List<ColumnaReporte> columnas, JsonNode fila) {
        List<String> celdas = new ArrayList<>();
        for (ColumnaReporte columna : columnas) {
            JsonNode valor = fila.get(columna.clave());
            if (valor == null || valor.isNull()) {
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

    /**
     * Ninguna palabra de un encabezado ni ningún valor se parte en el PDF. Un encabezado cortado a mitad de palabra
     * ("Variaci / ón") deja menos apariciones de esa palabra de las que hay en los títulos; un monto, porcentaje o fecha
     * partido ("100.00 / %") deja de aparecer en una sola línea. Los textos largos se verifican palabra por palabra
     * (los espacios duros mantienen unidos, por ejemplo, un estado con su cantidad).
     */
    private static void verificarSinCortes(String crudo, List<ColumnaReporte> columnas, List<JsonNode> filas,
                                           JsonNode totales) {
        String texto = crudo.replace('\u00A0', ' ');

        java.util.Map<String, Integer> esperadas = new java.util.LinkedHashMap<>();
        for (ColumnaReporte columna : columnas) {
            for (String palabra : columna.titulo().split("\\s+")) {
                esperadas.merge(palabra, 1, Integer::sum);
            }
        }
        esperadas.forEach((palabra, veces) -> {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(?<![\\p{L}\\p{N}])" + java.util.regex.Pattern.quote(palabra) + "(?![\\p{L}\\p{N}])")
                    .matcher(texto);
            int encontradas = 0;
            while (m.find()) {
                encontradas++;
            }
            assertTrue(encontradas >= veces, "El encabezado «" + palabra + "» se parte en el PDF (" + encontradas
                    + " de " + veces + ")\n" + texto);
        });

        List<JsonNode> todas = new ArrayList<>(filas);
        todas.add(totales);
        for (JsonNode fila : todas) {
            for (ColumnaReporte columna : columnas) {
                JsonNode valor = fila.get(columna.clave());
                if (valor == null || valor.isNull()) {
                    continue;
                }
                if (columna.tipo() == TipoColumna.TEXTO) {
                    // Cada palabra entera, y cada par con espacio duro (p. ej. «Listo 1») en una sola línea.
                    for (String palabra : valor.asText().split("[\\s·]+")) {
                        if (!palabra.isEmpty()) {
                            assertTrue(texto.contains(palabra.replace('\u00A0', ' ')),
                                    "Falta o se parte «" + palabra + "» de " + columna.clave() + "\n" + texto);
                        }
                    }
                } else {
                    Object objeto = columna.tipo() == TipoColumna.ENTERO ? (Object) valor.asLong() : valor.decimalValue();
                    String formateado = FormateadorValores.formatear(columna.tipo(), objeto);
                    assertTrue(texto.contains(formateado), columna.clave() + " = «" + formateado
                            + "» se parte o falta en el PDF\n" + texto);
                }
            }
        }
    }

    private static String textoPdf(byte[] pdf) throws Exception {
        try (PDDocument documento = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(documento).replace(' ', ' ');
        }
    }

    private static String normalizar(String texto) {
        return texto.replaceAll("\\s+", " ");
    }

    // ------------------------------------------------------------------ autorización

    @Test
    @DisplayName("autorización por contrato: cada rol ve y genera solo sus reportes específicos (200 / 403) y el catálogo coincide")
    void autorizacionPorRol() throws Exception {
        String[][] consultas = {
                {"RE-01", "?desde=2032-03-01&hasta=2032-03-14"},
                {"RE-02", "?desde=2032-04-01&hasta=2032-04-30"},
                {"RE-03", "?desde=2032-05-01&hasta=2032-05-31"},
                {"RE-04", "?promocionId=" + promocionDulces + "&desde=2032-06-07&hasta=2032-06-20"}};

        // Rol -> reportes específicos que puede generar.
        record Permiso(String rol, List<String> permitidos) {
        }
        List<Permiso> permisos = List.of(
                new Permiso(Roles.ADMINISTRADOR, List.of("RE-01", "RE-02", "RE-03", "RE-04")),
                new Permiso(Roles.JEFE_PRODUCCION, List.of("RE-01", "RE-02")),
                new Permiso(Roles.DESPACHADOR, List.of("RE-03")),
                new Permiso(Roles.BODEGUERO, List.of()));

        for (Permiso permiso : permisos) {
            mvc.perform(get("/reportes").with(como(permiso.rol()))).andExpect(status().isOk());
            for (String[] consulta : consultas) {
                String codigo = consulta[0];
                boolean permitido = permiso.permitidos().contains(codigo);
                mvc.perform(get("/reportes").with(como(permiso.rol())))
                        .andExpect(permitido
                                ? jsonPath("$[?(@.codigo=='" + codigo + "')]").isNotEmpty()
                                : jsonPath("$[?(@.codigo=='" + codigo + "')]").isEmpty());
                for (String salida : List.of("", "/pdf", "/xlsx")) {
                    mvc.perform(get("/reportes/" + codigo + salida + consulta[1]).accept(org.springframework.http.MediaType.ALL)
                                    .with(como(permiso.rol())))
                            .andExpect(permitido ? status().isOk() : status().isForbidden());
                }
            }
        }

        // El cajero y el cliente no tienen ningún reporte: ni el catálogo (por ruta).
        for (String rol : List.of(Roles.CAJERO, Roles.CLIENTE)) {
            mvc.perform(get("/reportes").with(como(rol))).andExpect(status().isForbidden());
            for (String[] consulta : consultas) {
                mvc.perform(get("/reportes/" + consulta[0] + consulta[1]).with(como(rol))).andExpect(status().isForbidden());
            }
        }
        mvc.perform(get("/reportes/RE-03" + consultas[2][1])).andExpect(status().isUnauthorized());
    }
}
