package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.config.TipoDocumentoCompra;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.CompraLineaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CompraRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProveedorRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CompraItemResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CompraResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProveedorResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Compra contra PostgreSQL real: movimientos, costo promedio, unicidad por proveedor y consultas. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CompraIntegracionTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private JdbcTemplate jdbc;

    /** Reloj del negocio (El Salvador): el mismo con el que el servicio decide si una fecha es futura. */
    @Autowired
    private Clock reloj;

    @Autowired
    private CompraService compraService;
    @Autowired
    private ProveedorService proveedorService;
    @Autowired
    private ProductoService productoService;
    @Autowired
    private MateriaPrimaService materiaPrimaService;
    @Autowired
    private CategoriaRepository categoriaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RolRepository rolRepository;

    private Usuario administrador;
    private ProveedorResponse proveedor;
    private ProductoResponse gaseosa;
    private MateriaPrimaResponse harina;

    @BeforeEach
    void preparar() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder().nombre("Admin prueba")
                .email("compras-it@sigpan.test").password("x")
                .rol(rolRepository.findByNombre("ADMINISTRADOR").orElseThrow()).build());
        administrador = usuario;
        Jwt jwt = new Jwt("t", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("alg", "HS256"), Map.of("sub", String.valueOf(usuario.getId())));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        Categoria bebidas = categoriaRepository.save(Categoria.builder().nombre("Bebidas IT").build());
        gaseosa = productoService.crear(ProductoRequest.builder().codigo("it-gas-1").nombre("Gaseosa IT")
                .precio(new BigDecimal("1.00")).categoriaId(bebidas.getId()).unidadVenta("botella")
                .especialidad(Especialidad.BOCADILLOS).tipo(TipoProducto.REVENTA).build());
        harina = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre("Harina IT")
                .descripcion("d").unidadMedida("kg").precio(BigDecimal.ONE).build());
        proveedor = proveedorService.crear(ProveedorRequest.builder().nombre("Proveedor IT")
                .contacto("Ana").telefono("2222-0000").email("it@proveedor.test").build());
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private CompraRequest compra(String numero, LocalDate fecha, CompraLineaRequest... lineas) {
        return CompraRequest.builder().proveedorId(proveedor.getId())
                .tipoDocumento(TipoDocumentoCompra.CCF).numeroDocumento(numero).fecha(fecha)
                .lineas(List.of(lineas)).build();
    }

    private CompraLineaRequest linea(Integer materiaId, Integer productoId, String cantidad, String costo) {
        return CompraLineaRequest.builder().materiaPrimaId(materiaId).productoId(productoId)
                .cantidad(new BigDecimal(cantidad)).costoUnitario(new BigDecimal(costo)).build();
    }

    @Test
    @DisplayName("Las compras suben el stock, promedian el costo de la reventa y se consultan por filtros")
    void flujoCompleto() throws Exception {
        LocalDate hoy = LocalDate.now(reloj);

        CompraResponse primera = compraService.registrar(compra("A-1", hoy.minusDays(3),
                linea(null, gaseosa.getId(), "24", "0.40"), linea(harina.getId(), null, "10", "1.20")));
        compraService.registrar(compra("A-2", hoy.minusDays(1),
                linea(null, gaseosa.getId(), "24", "0.60")));

        assertEquals(0, new BigDecimal("21.60").compareTo(primera.getTotal()));

        ProductoResponse reventa = productoService.buscarPorId(gaseosa.getId());
        assertEquals(48, reventa.getDisponible());
        assertEquals(0, new BigDecimal("0.50").compareTo(reventa.getCostoPromedio()));
        assertEquals(TipoProducto.REVENTA, reventa.getTipo());
        assertEquals(1, productoService.listar(TipoProducto.REVENTA).stream()
                .filter(p -> p.getId().equals(gaseosa.getId())).count());

        assertEquals(2, compraService.listar(proveedor.getId(), null, null, null).size());
        assertEquals(1, compraService.listar(proveedor.getId(), hoy.minusDays(2), hoy, null).size());
        assertEquals("A-2", compraService.listar(null, null, null, "a-2").get(0).getNumeroDocumento());
        assertEquals(2, compraService.buscarPorId(primera.getId()).getLineas().size());

        List<CompraItemResponse> ultimas = compraService.ultimas(null, gaseosa.getId(), 5);
        assertEquals(2, ultimas.size());
        assertEquals("A-2", ultimas.get(0).getNumeroDocumento());
        assertEquals("Proveedor IT", ultimas.get(0).getProveedor());
        assertEquals(1, compraService.ultimas(harina.getId(), null, 5).size());

        ProveedorResponse resumen = proveedorService.buscarPorId(proveedor.getId());
        assertEquals(2L, resumen.getCompras());
    }

    @Test
    @DisplayName("Un documento repetido del mismo proveedor responde 409 y no deja entradas a medias")
    void documentoRepetido() throws Exception {
        compraService.registrar(compra("B-1", LocalDate.now(reloj), linea(null, gaseosa.getId(), "5", "0.50")));

        assertThrows(ConflictoException.class, () -> compraService.registrar(
                compra("B-1", LocalDate.now(reloj), linea(null, gaseosa.getId(), "5", "0.50"))));

        assertEquals(5, productoService.buscarPorId(gaseosa.getId()).getDisponible());
    }

    @Test
    @DisplayName("DEF-22: una compra de seis líneas responde 201 y queda en la bitácora con su resumen")
    void compraDeVariasLineas() throws Exception {
        List<CompraLineaRequest> lineas = new ArrayList<>();
        lineas.add(linea(null, gaseosa.getId(), "24", "0.40"));
        lineas.add(linea(harina.getId(), null, "10", "1.20"));
        for (String nombre : List.of("Azúcar IT", "Levadura IT", "Mantequilla IT", "Sal IT")) {
            MateriaPrimaResponse insumo = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre(nombre)
                    .descripcion("d").unidadMedida("kg").precio(BigDecimal.ONE).build());
            lineas.add(linea(insumo.getId(), null, "3", "2.50"));
        }
        CompraRequest request = CompraRequest.builder().proveedorId(proveedor.getId())
                .tipoDocumento(TipoDocumentoCompra.CCF).numeroDocumento("D-6").fecha(LocalDate.now(reloj))
                .lineas(lineas).build();

        String cuerpo = mvc.perform(post("/compras").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request))
                        .with(jwt().jwt(t -> t.subject(String.valueOf(administrador.getId()))
                                        .claim(SeguridadConfig.CLAIM_ROL, "ADMINISTRADOR"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineas.length()").value(6))
                .andReturn().getResponse().getContentAsString();
        Integer compraId = json.readTree(cuerpo).get("id").asInt();

        String valor = jdbc.queryForObject("SELECT valor FROM logs WHERE mensaje = ?", String.class,
                "Se registró la compra CCF D-6 a Proveedor IT");
        JsonNode resumen = json.readTree(valor);
        assertEquals(compraId, resumen.get("id").asInt());
        assertEquals("CCF D-6", resumen.get("documento").asText());
        assertEquals("Proveedor IT", resumen.get("proveedor").asText());
        assertEquals(6, resumen.get("lineas").asInt());
        assertEquals(0, new BigDecimal("51.60").compareTo(resumen.get("total").decimalValue()));

        // La columna ya no tiene tope: un valor largo de otro flujo tambien cabe (V42).
        assertEquals("text", jdbc.queryForObject("""
                SELECT data_type FROM information_schema.columns
                WHERE table_name = 'logs' AND column_name = 'valor'""", String.class));
    }

    @Test
    @DisplayName("Un proveedor con compras no se borra: se desactiva")
    void proveedorConComprasSeDesactiva() throws Exception {
        compraService.registrar(compra("C-1", LocalDate.now(reloj), linea(harina.getId(), null, "1", "1")));

        proveedorService.eliminar(proveedor.getId());

        assertTrue(!proveedorService.buscarPorId(proveedor.getId()).getActivo());
    }
}
