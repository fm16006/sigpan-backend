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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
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
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.FiltroVentas;
import ues.edu.sv.panaderia.reportes.consulta.ConsultasVentasBase.ResumenVentas;
import ues.edu.sv.panaderia.reportes.modelo.CategoriaReporte;
import ues.edu.sv.panaderia.reportes.modelo.ColumnaReporte;
import ues.edu.sv.panaderia.reportes.modelo.DatosReporte;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;
import ues.edu.sv.panaderia.reportes.modelo.TipoColumna;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Motor de reportes contra PostgreSQL real con un conjunto de datos conocido (2031, para no chocar con
 * nada): cifras exactas de RG-01, anuladas fuera (DD-01), pedidos en línea solo ENTREGADO (DD-07), consistencia entre JSON, PDF y XLSX (criterio 3),
 * validación de parámetros y autorización por rol.
 *
 * <pre>
 *  #  fecha             sucursal  tipo       estado     subtotal  desc   gravadas exentas  iva    total
 *  1  2031-03-02 10:00  PRI       MOSTRADOR  COMPLETADA  10.00    0.00    8.85    0.00    1.15   10.00
 *  2  2031-03-02 15:30  PRI       MOSTRADOR  COMPLETADA  25.00    2.50   19.91    0.00    2.59   22.50
 *  3  2031-03-02 18:00  PRI       EN_LINEA   ENTREGADO   40.00    0.00   26.55   10.00    3.45   40.00
 *  4  2031-03-02 19:00  PRI       MOSTRADOR  CANCELADO   99.99  (no cuenta)
 *  5  2031-03-02 20:00  PRI       EN_LINEA   CANCELADO   77.00  (no cuenta)
 *  6  2031-03-03 09:00  NOR       MOSTRADOR  COMPLETADA  15.00    0.00   13.27    0.00    1.73   15.00
 *  7  2031-03-03 23:59  PRI       EN_LINEA   PENDIENTE    8.00  (reserva, no cuenta: DD-07)
 *  8  2031-03-04 00:00  PRI       MOSTRADOR  ANULADA     50.00  (no cuenta)
 * 11  2031-03-04 10:00  PRI       EN_LINEA   LISTO       20.00  (reserva, no cuenta: DD-07)
 *  9  2031-04-01 08:00  PRI       MOSTRADOR  COMPLETADA  12.00    0.00   10.62    0.00    1.38   12.00
 * 10  2031-04-15 12:00  PRI       EN_LINEA   ENTREGADO   30.00    0.00   26.55    0.00    3.45   30.00
 * </pre>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportesIntegracionTest {

    private static final String DESDE = "2031-03-01";
    private static final String HASTA = "2031-04-30";
    private static final Path MUESTRAS = Path.of("D:/sigpan-wt/i-reportes/muestras");

    /** Reporte de prueba que solo puede generar el ADMINISTRADOR: verifica la autorización por contrato. */
    @TestConfiguration
    static class ReportePruebaConfig {
        @Bean
        Reporte reporteSoloAdministrador() {
            return new Reporte() {
                @Override
                public String codigo() {
                    return "ZZ-01";
                }

                @Override
                public DefinicionReporte definicion() {
                    return new DefinicionReporte("ZZ-01", "Solo administración", "solo-admin",
                            CategoriaReporte.SUMARIZADO, "Prueba de autorización por contrato",
                            List.of(), List.of(ColumnaReporte.de("a", "A", TipoColumna.TEXTO)),
                            List.of(Roles.ADMINISTRADOR), true, null);
                }

                @Override
                public DatosReporte consultar(ParametrosReporte parametros) {
                    return new DatosReporte(List.of(Map.of("a", "x")), null);
                }
            };
        }
    }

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
    @Autowired
    private ConsultasVentasBase consultasBase;

    private Usuario gerente;
    private Sucursal principal;
    private Sucursal norte;

    @BeforeEach
    void datos() {
        Rol rol = rolRepository.findByNombre(Roles.ADMINISTRADOR)
                .orElseGet(() -> rolRepository.save(Rol.builder().nombre(Roles.ADMINISTRADOR).build()));
        gerente = usuarioRepository.save(Usuario.builder().nombre("Ana María Gerente")
                .email("ana.gerente@reportes.test").password("x").rol(rol).build());
        principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();
        norte = sucursalRepository.save(Sucursal.builder().nombre("Norte").codigo("NOR").build());

        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-03-02T10:00", "10.00", "0.00", "8.85", "0.00", "1.15", "10.00");
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-03-02T15:30", "25.00", "2.50", "19.91", "0.00", "2.59", "22.50");
        venta(principal, "EN_LINEA", "ENTREGADO", "2031-03-02T18:00", "40.00", "0.00", "26.55", "10.00", "3.45", "40.00");
        venta(principal, "MOSTRADOR", "CANCELADO", "2031-03-02T19:00", "99.99", "0.00", "88.49", "0.00", "11.50", "99.99");
        venta(principal, "EN_LINEA", "CANCELADO", "2031-03-02T20:00", "77.00", "0.00", "68.14", "0.00", "8.86", "77.00");
        venta(norte, "MOSTRADOR", "COMPLETADA", "2031-03-03T09:00", "15.00", "0.00", "13.27", "0.00", "1.73", "15.00");
        // Pedidos en línea sin entregar: son una reserva, no una venta (DD-07). No deben contar.
        venta(principal, "EN_LINEA", "PENDIENTE", "2031-03-03T23:59:59", "8.00", "1.00", "6.19", "0.00", "0.81", "7.00");
        venta(principal, "EN_LINEA", "LISTO", "2031-03-04T10:00", "20.00", "0.00", "17.70", "0.00", "2.30", "20.00");
        venta(principal, "MOSTRADOR", "ANULADA", "2031-03-04T00:00", "50.00", "0.00", "44.25", "0.00", "5.75", "50.00");
        venta(principal, "MOSTRADOR", "COMPLETADA", "2031-04-01T08:00", "12.00", "0.00", "10.62", "0.00", "1.38", "12.00");
        venta(principal, "EN_LINEA", "ENTREGADO", "2031-04-15T12:00", "30.00", "0.00", "26.55", "0.00", "3.45", "30.00");
    }

    private void venta(Sucursal sucursal, String tipo, String estado, String fecha, String subtotal, String descuento,
                       String gravadas, String exentas, String iva, String total) {
        ventaRepository.saveAndFlush(Venta.builder().usuario(gerente).sucursal(sucursal).tipo(tipo).estado(estado)
                .fecha(LocalDateTime.parse(fecha)).subtotal(new BigDecimal(subtotal))
                .descuento(new BigDecimal(descuento)).ventasGravadas(new BigDecimal(gravadas))
                .ventasExentas(new BigDecimal(exentas)).iva(new BigDecimal(iva)).total(new BigDecimal(total)).build());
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
        assertEquals(0, new BigDecimal(esperado).compareTo(valor.decimalValue()),
                "esperado " + esperado + " pero fue " + valor);
    }

    private static final String RG01 = "/reportes/RG-01?desde=" + DESDE + "&hasta=" + HASTA;

    // ---------------------------------------------------------------- cifras exactas

    @Test
    @DisplayName("RG-01 por día: cifras exactas, sin las canceladas ni las anuladas (DD-01)")
    void porDia() throws Exception {
        JsonNode r = verJson(RG01 + "&agrupacion=DIA");

        assertEquals("RG-01", r.get("codigo").asText());
        JsonNode filas = r.get("filas");
        assertEquals(4, filas.size());

        assertEquals("02/03/2031", filas.get(0).get("periodo").asText());
        assertEquals(3, filas.get(0).get("ventas").asInt());
        assertEquals(2, filas.get(0).get("ventasMostrador").asInt());
        assertEquals(1, filas.get(0).get("ventasEnLinea").asInt());
        assertDinero("75.00", filas.get(0).get("subtotal"));
        assertDinero("2.50", filas.get(0).get("descuentos"));
        assertDinero("55.31", filas.get(0).get("ventasGravadas"));
        assertDinero("10.00", filas.get(0).get("ventasExentas"));
        assertDinero("7.19", filas.get(0).get("iva"));
        assertDinero("72.50", filas.get(0).get("total"));
        assertDinero("24.17", filas.get(0).get("ticketPromedio"));

        // 03/03: solo la venta de mostrador de Norte; el pedido PENDIENTE de las 23:59 es reserva.
        assertEquals("03/03/2031", filas.get(1).get("periodo").asText());
        assertEquals(1, filas.get(1).get("ventas").asInt());
        assertEquals(1, filas.get(1).get("ventasMostrador").asInt());
        assertEquals(0, filas.get(1).get("ventasEnLinea").asInt());
        assertDinero("15.00", filas.get(1).get("total"));
        assertDinero("15.00", filas.get(1).get("ticketPromedio"));

        assertEquals("01/04/2031", filas.get(2).get("periodo").asText());
        assertDinero("12.00", filas.get(2).get("total"));
        assertEquals("15/04/2031", filas.get(3).get("periodo").asText());
        assertDinero("30.00", filas.get(3).get("total"));

        JsonNode t = r.get("totales");
        assertEquals("Totales", t.get("periodo").asText());
        assertEquals(6, t.get("ventas").asInt());
        assertEquals(4, t.get("ventasMostrador").asInt());
        assertEquals(2, t.get("ventasEnLinea").asInt());
        assertDinero("132.00", t.get("subtotal"));
        assertDinero("2.50", t.get("descuentos"));
        assertDinero("105.75", t.get("ventasGravadas"));
        assertDinero("10.00", t.get("ventasExentas"));
        assertDinero("13.75", t.get("iva"));
        assertDinero("129.50", t.get("total"));
        assertDinero("21.58", t.get("ticketPromedio"));
        // gravadas + exentas + IVA = total
        assertEquals(0, t.get("ventasGravadas").decimalValue().add(t.get("ventasExentas").decimalValue())
                .add(t.get("iva").decimalValue()).compareTo(t.get("total").decimalValue()));
    }

    @Test
    @DisplayName("RG-01 por mes agrupa bien y conserva los mismos totales")
    void porMes() throws Exception {
        JsonNode r = verJson(RG01 + "&agrupacion=MES");
        JsonNode filas = r.get("filas");

        assertEquals(2, filas.size());
        assertEquals("Marzo 2031", filas.get(0).get("periodo").asText());
        assertEquals(4, filas.get(0).get("ventas").asInt());
        assertEquals(3, filas.get(0).get("ventasMostrador").asInt());
        assertEquals(1, filas.get(0).get("ventasEnLinea").asInt());
        assertDinero("90.00", filas.get(0).get("subtotal"));
        assertDinero("2.50", filas.get(0).get("descuentos"));
        assertDinero("68.58", filas.get(0).get("ventasGravadas"));
        assertDinero("8.92", filas.get(0).get("iva"));
        assertDinero("87.50", filas.get(0).get("total"));
        assertDinero("21.88", filas.get(0).get("ticketPromedio"));

        assertEquals("Abril 2031", filas.get(1).get("periodo").asText());
        assertEquals(2, filas.get(1).get("ventas").asInt());
        assertDinero("42.00", filas.get(1).get("total"));
        assertDinero("21.00", filas.get(1).get("ticketPromedio"));

        assertEquals(6, r.get("totales").get("ventas").asInt());
        assertDinero("129.50", r.get("totales").get("total"));
    }

    @Test
    @DisplayName("RG-01 por semana (lunes a domingo) recorta las semanas al rango pedido")
    void porSemana() throws Exception {
        JsonNode r = verJson(RG01 + "&agrupacion=SEMANA");
        JsonNode filas = r.get("filas");

        assertEquals(4, filas.size());
        assertTrue(filas.get(0).get("periodo").asText().endsWith("01/03/2031 al 02/03/2031"),
                filas.get(0).get("periodo").asText());
        assertEquals(3, filas.get(0).get("ventas").asInt());
        assertTrue(filas.get(1).get("periodo").asText().endsWith("03/03/2031 al 09/03/2031"));
        assertEquals(1, filas.get(1).get("ventas").asInt());
        assertDinero("129.50", r.get("totales").get("total"));
    }

    @Test
    @DisplayName("los parámetros y el rango de fechas se aplican al resultado (criterio 1)")
    void parametrosAplicados() throws Exception {
        // El 03/03 solo hay una venta neta: la de las 23:59:59 es un pedido PENDIENTE (reserva).
        JsonNode soloMarzo3 = verJson("/reportes/RG-01?desde=2031-03-03&hasta=2031-03-03");
        assertEquals(1, soloMarzo3.get("totales").get("ventas").asInt());
        assertDinero("15.00", soloMarzo3.get("totales").get("total"));

        // desde excluye lo anterior
        JsonNode abril = verJson("/reportes/RG-01?desde=2031-03-04&hasta=2031-04-30");
        assertEquals(2, abril.get("totales").get("ventas").asInt());
        assertDinero("42.00", abril.get("totales").get("total"));

        JsonNode sucursalNorte = verJson(RG01 + "&sucursalId=" + norte.getId());
        assertEquals(1, sucursalNorte.get("totales").get("ventas").asInt());
        assertDinero("15.00", sucursalNorte.get("totales").get("total"));

        // En línea: solo los ENTREGADO (#3 y #10); el PENDIENTE y el LISTO no cuentan.
        JsonNode enLinea = verJson(RG01 + "&canal=EN_LINEA");
        assertEquals(2, enLinea.get("totales").get("ventas").asInt());
        assertEquals(0, enLinea.get("totales").get("ventasMostrador").asInt());
        assertDinero("70.00", enLinea.get("totales").get("total"));

        JsonNode mostrador = verJson(RG01 + "&canal=MOSTRADOR");
        assertEquals(4, mostrador.get("totales").get("ventas").asInt());
        assertDinero("59.50", mostrador.get("totales").get("total"));

        JsonNode vacio = verJson("/reportes/RG-01?desde=2030-01-01&hasta=2030-01-31");
        assertEquals(0, vacio.get("filas").size());
        assertEquals(0, vacio.get("totales").get("ventas").asInt());
        assertDinero("0.00", vacio.get("totales").get("total"));
    }

    @Test
    @DisplayName("sin parámetros aplica los valores por defecto del contrato (este mes, por día)")
    void valoresPorDefecto() throws Exception {
        JsonNode r = verJson("/reportes/RG-01");
        JsonNode parametros = r.get("metadatos").get("parametros");
        assertEquals("Período", parametros.get(0).get("etiqueta").asText());
        assertEquals("Día", parametros.get(1).get("valor").asText());
        assertEquals("Todas", parametros.get(2).get("valor").asText());
    }

    @Test
    @DisplayName("paginación: las filas se pagan, los totales son de todo el resultado")
    void paginacion() throws Exception {
        JsonNode r = verJson(RG01 + "&agrupacion=DIA&page=1&size=3");
        assertEquals(1, r.get("filas").size());
        assertEquals("15/04/2031", r.get("filas").get(0).get("periodo").asText());
        assertEquals(1, r.get("paginacion").get("pagina").asInt());
        assertEquals(3, r.get("paginacion").get("tamano").asInt());
        assertEquals(4, r.get("paginacion").get("totalFilas").asInt());
        assertEquals(2, r.get("paginacion").get("totalPaginas").asInt());
        assertEquals(6, r.get("totales").get("ventas").asInt());

        mvc.perform(get(RG01 + "&size=0").with(como(Roles.ADMINISTRADOR))).andExpect(status().isBadRequest());
        mvc.perform(get(RG01 + "&size=100000").with(como(Roles.ADMINISTRADOR))).andExpect(status().isBadRequest());
        mvc.perform(get(RG01 + "&page=-1").with(como(Roles.ADMINISTRADOR))).andExpect(status().isBadRequest());
    }

    // ---------------------------------------------------------------- una sola definición de "venta neta"

    @Test
    @DisplayName("la consulta base de ventas netas excluye canceladas y anuladas y RG-01 coincide con ella (criterio 3)")
    void consultaBaseUnicaDefinicion() throws Exception {
        LocalDate desde = LocalDate.parse(DESDE);
        LocalDate hasta = LocalDate.parse(HASTA);

        // Verificación 1: la capa base, contra el conteo crudo de la tabla.
        Long enTabla = jdbc.queryForObject("SELECT COUNT(*) FROM ventas WHERE fecha >= '2031-03-01' AND fecha < '2031-05-01'",
                Long.class);
        assertEquals(11, enTabla);
        ResumenVentas base = consultasBase.resumen(new FiltroVentas(desde, hasta, null, null));
        assertEquals(6, base.ventas());
        assertEquals(0, new BigDecimal("129.50").compareTo(base.total()));
        assertEquals(0, new BigDecimal("13.75").compareTo(base.iva()));

        // Por canal: mostrador sin anuladas; en línea solo entregados (DD-07).
        assertEquals(4, consultasBase.resumen(new FiltroVentas(desde, hasta, null, "MOSTRADOR")).ventas());
        ResumenVentas enLinea = consultasBase.resumen(new FiltroVentas(desde, hasta, null, "EN_LINEA"));
        assertEquals(2, enLinea.ventas());
        assertEquals(0, new BigDecimal("70.00").compareTo(enLinea.total()));

        // Verificación 2: RG-01, con cualquier agrupación, da exactamente las cifras de la capa base.
        for (String agrupacion : List.of("DIA", "SEMANA", "MES")) {
            JsonNode t = verJson(RG01 + "&agrupacion=" + agrupacion).get("totales");
            assertEquals(base.ventas(), t.get("ventas").asLong(), agrupacion);
            assertEquals(0, base.subtotal().compareTo(t.get("subtotal").decimalValue()), agrupacion);
            assertEquals(0, base.descuento().compareTo(t.get("descuentos").decimalValue()), agrupacion);
            assertEquals(0, base.ventasGravadas().compareTo(t.get("ventasGravadas").decimalValue()), agrupacion);
            assertEquals(0, base.ventasExentas().compareTo(t.get("ventasExentas").decimalValue()), agrupacion);
            assertEquals(0, base.iva().compareTo(t.get("iva").decimalValue()), agrupacion);
            assertEquals(0, base.total().compareTo(t.get("total").decimalValue()), agrupacion);
        }

        // Las anuladas siguen en la tabla (DD-01: no se borran), solo quedan fuera de las cifras.
        Long anuladas = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ventas WHERE estado IN ('CANCELADO','ANULADA') AND fecha >= '2031-03-01' AND fecha < '2031-05-01'",
                Long.class);
        assertEquals(3, anuladas);

        // Los pedidos en línea sin entregar también siguen en la tabla, como reserva (DD-07).
        Long reservas = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ventas WHERE tipo = 'EN_LINEA' AND estado IN ('PENDIENTE','EN_PREPARACION','LISTO') "
                        + "AND fecha >= '2031-03-01' AND fecha < '2031-05-01'", Long.class);
        assertEquals(2, reservas);
    }

    // ---------------------------------------------------------------- consistencia JSON = PDF = XLSX

    @Test
    @DisplayName("el JSON, el PDF y el XLSX del mismo reporte con los mismos parámetros traen las mismas cifras (criterio 2 y 3)")
    void consistenciaEntreSalidas() throws Exception {
        for (String agrupacion : List.of("DIA", "MES")) {
            String consulta = "?desde=" + DESDE + "&hasta=" + HASTA + "&agrupacion=" + agrupacion;

            JsonNode pantalla = verJson("/reportes/RG-01" + consulta);

            MvcResult pdfRespuesta = mvc.perform(get("/reportes/RG-01/pdf" + consulta).with(como(Roles.ADMINISTRADOR)))
                    .andExpect(status().isOk()).andReturn();
            MvcResult xlsxRespuesta = mvc.perform(get("/reportes/RG-01/xlsx" + consulta).with(como(Roles.ADMINISTRADOR)))
                    .andExpect(status().isOk()).andReturn();

            assertEquals("attachment; filename=\"RG-01_ventas-globales_2031-03-01_2031-04-30.pdf\"",
                    pdfRespuesta.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION));
            assertEquals("attachment; filename=\"RG-01_ventas-globales_2031-03-01_2031-04-30.xlsx\"",
                    xlsxRespuesta.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION));
            assertEquals("application/pdf", pdfRespuesta.getResponse().getContentType());
            assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    xlsxRespuesta.getResponse().getContentType());

            byte[] pdf = pdfRespuesta.getResponse().getContentAsByteArray();
            byte[] xlsx = xlsxRespuesta.getResponse().getContentAsByteArray();

            if (agrupacion.equals("DIA")) {
                guardarMuestra("RG-01_ventas-globales_2031-03-01_2031-04-30.pdf", pdf);
                guardarMuestra("RG-01_ventas-globales_2031-03-01_2031-04-30.xlsx", xlsx);
            }

            List<ColumnaReporte> columnas = columnasDe(pantalla);
            List<JsonNode> filas = new ArrayList<>();
            pantalla.get("filas").forEach(filas::add);
            JsonNode totales = pantalla.get("totales");

            // XLSX: mismas filas y mismos valores numéricos.
            try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
                Sheet hoja = libro.getSheetAt(0);
                int encabezado = hoja.getPaneInformation().getHorizontalSplitPosition() - 1;
                assertEquals("Período", hoja.getRow(encabezado).getCell(0).getStringCellValue());

                for (int i = 0; i < filas.size(); i++) {
                    compararFilaXlsx(hoja.getRow(encabezado + 1 + i), columnas, filas.get(i));
                }
                compararFilaXlsx(hoja.getRow(encabezado + 1 + filas.size()), columnas, totales);
                assertEquals(encabezado + 2 + filas.size(), hoja.getLastRowNum() + 1, "sin filas de más");
            }

            // PDF: cada fila y la de totales aparecen con las mismas cifras, formateadas como en pantalla.
            String textoPdf = normalizar(PdfReporteExportadorTest.texto(pdf));
            for (JsonNode fila : filas) {
                assertTrue(textoPdf.contains(normalizar(lineaDe(columnas, fila))),
                        "Falta en el PDF: " + lineaDe(columnas, fila) + "\n" + textoPdf);
            }
            assertTrue(textoPdf.contains(normalizar(lineaDe(columnas, totales))),
                    "Falta en el PDF: " + lineaDe(columnas, totales) + "\n" + textoPdf);

            // Encabezado del PDF: empresa, parámetros aplicados, usuario y fecha.
            assertTrue(textoPdf.contains("Panadería SigPan"), textoPdf);
            assertTrue(textoPdf.contains("RG-01 · Ventas globales por período"), textoPdf);
            assertTrue(textoPdf.contains("Período: 01/03/2031 al 30/04/2031"), textoPdf);
            assertTrue(textoPdf.contains("Ana María Gerente"), textoPdf);
            assertTrue(textoPdf.contains("Página 1 de 1"), textoPdf);
        }
    }

    private static List<ColumnaReporte> columnasDe(JsonNode pantalla) {
        List<ColumnaReporte> columnas = new ArrayList<>();
        pantalla.get("columnas").forEach(c -> columnas.add(ColumnaReporte.de(
                c.get("clave").asText(), c.get("titulo").asText(), TipoColumna.valueOf(c.get("tipo").asText()))));
        return columnas;
    }

    private static void compararFilaXlsx(Row fila, List<ColumnaReporte> columnas, JsonNode esperada) {
        for (int i = 0; i < columnas.size(); i++) {
            ColumnaReporte columna = columnas.get(i);
            JsonNode valor = esperada.get(columna.clave());
            switch (columna.tipo()) {
                case TEXTO -> assertEquals(valor.asText(), fila.getCell(i).getStringCellValue());
                case ENTERO -> assertEquals(valor.asLong(), (long) fila.getCell(i).getNumericCellValue());
                default -> assertEquals(0, valor.decimalValue().compareTo(
                                BigDecimal.valueOf(fila.getCell(i).getNumericCellValue()).setScale(2, java.math.RoundingMode.HALF_UP)),
                        columna.clave() + ": " + valor + " vs " + fila.getCell(i).getNumericCellValue());
            }
        }
    }

    /** La fila tal como la formatea el PDF: valores separados por espacio. */
    private static String lineaDe(List<ColumnaReporte> columnas, JsonNode fila) {
        List<String> celdas = new ArrayList<>();
        for (ColumnaReporte columna : columnas) {
            JsonNode valor = fila.get(columna.clave());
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

    private static void guardarMuestra(String nombre, byte[] contenido) throws Exception {
        Files.createDirectories(MUESTRAS);
        Files.write(MUESTRAS.resolve(nombre), contenido);
    }

    // ---------------------------------------------------------------- validación

    @Test
    @DisplayName("parámetros inválidos: 400 con un mensaje en español por campo")
    void validacion() throws Exception {
        mvc.perform(get("/reportes/RG-01?desde=2031-04-30&hasta=2031-03-01").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.hasta").value("La fecha final no puede ser anterior a la inicial."));

        mvc.perform(get("/reportes/RG-01?desde=2030-01-01&hasta=2031-12-31").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.hasta").value(org.hamcrest.Matchers.containsString("366")));

        mvc.perform(get("/reportes/RG-01/pdf?desde=ayer&hasta=2031-12-31&agrupacion=ANIO&canal=X&sucursalId=99999&extra=1")
                        .with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Revisá los parámetros del reporte."))
                .andExpect(jsonPath("$.errors.desde").value(org.hamcrest.Matchers.containsString("fecha válida")))
                .andExpect(jsonPath("$.errors.agrupacion").value(org.hamcrest.Matchers.containsString("no es válida")))
                .andExpect(jsonPath("$.errors.canal").value(org.hamcrest.Matchers.containsString("no es válida")))
                .andExpect(jsonPath("$.errors.sucursalId").value(org.hamcrest.Matchers.containsString("no es válida")))
                .andExpect(jsonPath("$.errors.extra").value("Parámetro no reconocido."));

        mvc.perform(get("/reportes/RG-01/xlsx?desde=2031-04-30&hasta=2031-03-01").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("un reporte que no existe responde 404")
    void noExiste() throws Exception {
        mvc.perform(get("/reportes/RG-77").with(como(Roles.ADMINISTRADOR))).andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- autorización

    @Test
    @DisplayName("el catálogo solo trae los reportes que el rol puede generar, con el contrato completo")
    void catalogoPorRol() throws Exception {
        mvc.perform(get("/reportes").with(como(Roles.ADMINISTRADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].nombre").value("Ventas globales por período"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].categoria").value("GENERAL"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].descripcion").value(org.hamcrest.Matchers.hasItem(
                        org.hamcrest.Matchers.containsString("comparar el desempeño entre períodos"))))
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].parametros[0].tipo").value("RANGO_FECHAS"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].parametros[0].claveHasta").value("hasta"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].parametros[1].opciones[1].valor").value("SEMANA"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].columnas[4].tipo").value("MONEDA"))
                .andExpect(jsonPath("$[?(@.codigo=='ZZ-01')]").isNotEmpty());

        mvc.perform(get("/reportes").with(como(Roles.JEFE_PRODUCCION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.codigo=='ZZ-01')]").isEmpty());
    }

    @Test
    @DisplayName("403 si el rol no puede el reporte: por ruta (cajero, cliente) y por contrato (jefe de producción)")
    void autorizacion() throws Exception {
        // El cajero y el cliente no tienen ningún reporte: ni siquiera el catálogo.
        for (String rol : List.of(Roles.CAJERO, Roles.CLIENTE)) {
            for (String ruta : List.of("/reportes", "/reportes/RG-01", "/reportes/RG-01/pdf", "/reportes/RG-01/xlsx")) {
                mvc.perform(get(ruta + (ruta.length() > 9 ? "?desde=" + DESDE + "&hasta=" + HASTA : "")).with(como(rol)))
                        .andExpect(status().isForbidden());
            }
        }
        // El bodeguero y el despachador ven el catálogo (tienen sus propios reportes), pero no RG-01:
        // el contrato del reporte decide (403) y el catálogo no se lo ofrece.
        for (String rol : List.of(Roles.BODEGUERO, Roles.DESPACHADOR)) {
            mvc.perform(get("/reportes").with(como(rol)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.codigo == 'RG-01')]").isEmpty());
            for (String ruta : List.of("/reportes/RG-01", "/reportes/RG-01/pdf", "/reportes/RG-01/xlsx")) {
                mvc.perform(get(ruta + "?desde=" + DESDE + "&hasta=" + HASTA).with(como(rol)))
                        .andExpect(status().isForbidden());
            }
        }
        mvc.perform(get("/reportes/RG-01")).andExpect(status().isUnauthorized());

        // JEFE_PRODUCCION pasa la ruta, pero ZZ-01 solo admite al administrador y expone costos.
        mvc.perform(get("/reportes/ZZ-01").with(como(Roles.JEFE_PRODUCCION))).andExpect(status().isForbidden());
        mvc.perform(get("/reportes/ZZ-01/pdf").with(como(Roles.JEFE_PRODUCCION))).andExpect(status().isForbidden());
        mvc.perform(get("/reportes/ZZ-01/xlsx").with(como(Roles.JEFE_PRODUCCION))).andExpect(status().isForbidden());
        mvc.perform(get("/reportes/ZZ-01").with(como(Roles.ADMINISTRADOR))).andExpect(status().isOk());

        // El jefe de producción sí genera RG-01 en las tres salidas.
        for (String salida : List.of("", "/pdf", "/xlsx")) {
            mvc.perform(get("/reportes/RG-01" + salida + "?desde=" + DESDE + "&hasta=" + HASTA)
                    .accept(MediaType.ALL).with(como(Roles.JEFE_PRODUCCION))).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("las entradas de la lista de sucursales del contrato salen de la base")
    void opcionesDeSucursal() throws Exception {
        mvc.perform(get("/reportes").with(como(Roles.ADMINISTRADOR)))
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].parametros[2].clave").value("sucursalId"))
                .andExpect(jsonPath("$[?(@.codigo=='RG-01')].parametros[2].opciones[?(@.etiqueta=='Norte')].valor")
                        .value(String.valueOf(norte.getId())));
    }
}
