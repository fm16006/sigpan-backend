package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CostoUnitarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ExplosionMaterialesResponse;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaDetalleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.MovimientoProducto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.FormulaVersionRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;
import ues.edu.sv.panaderia.repository.MovimientoProductoRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.reportes.detallados.Rd02OrdenProduccionDetalle;
import ues.edu.sv.panaderia.reportes.modelo.ParametrosReporte;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * DEF-23 (HU-17) y HU-21 contra PostgreSQL real: la orden descarga, se previsualiza y se costea con la version de la
 * formula con que se confirmo, aunque la formula cambie despues; lo que no salio queda como merma de proceso en el
 * kardex del producto.
 */
@SpringBootTest
@Transactional
class ProduccionVersionIntegracionTest {

    @Autowired
    private ProduccionService produccionService;
    @Autowired
    private FormulaService formulaService;
    @Autowired
    private FormulaDetalleService formulaDetalleService;
    @Autowired
    private ProductoService productoService;
    @Autowired
    private MateriaPrimaService materiaPrimaService;
    @Autowired
    private MovimientoInventarioService movimientoInventarioService;
    @Autowired
    private InventarioSucursalService inventarioSucursalService;
    @Autowired
    private MovimientoInventarioRepository movimientoInventarioRepository;
    @Autowired
    private MovimientoProductoRepository movimientoProductoRepository;
    @Autowired
    private FormulaVersionRepository formulaVersionRepository;
    @Autowired
    private CategoriaRepository categoriaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RolRepository rolRepository;
    @Autowired
    private Rd02OrdenProduccionDetalle rd02;

    private ProductoResponse pan;
    private MateriaPrimaResponse harina;
    private FormulaResponse formula;
    private FormulaDetalleResponse lineaHarina;

    @BeforeEach
    void preparar() throws Exception {
        Usuario usuario = usuarioRepository.save(Usuario.builder().nombre("Jefe prueba")
                .email("produccion-version-it@sigpan.test").password("x")
                .rol(rolRepository.findByNombre("ADMINISTRADOR").orElseThrow()).build());
        Jwt jwt = new Jwt("t", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("alg", "HS256"), Map.of("sub", String.valueOf(usuario.getId())));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        Categoria panes = categoriaRepository.save(Categoria.builder().nombre("Panes DEF23").build());
        pan = productoService.crear(ProductoRequest.builder().codigo("def23-pan").nombre("Pan DEF23")
                .precio(new BigDecimal("0.15")).categoriaId(panes.getId()).unidadVenta("pieza")
                .especialidad(Especialidad.BOCADILLOS).tipo(TipoProducto.ELABORADO).build());
        harina = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre("Harina DEF23")
                .descripcion("Harina").unidadMedida("kg").precio(BigDecimal.ONE).build());

        // v1: 100 piezas por lote con 4 kg de harina.
        formula = formulaService.crear(FormulaRequest.builder().nombre("Pan DEF23 base").descripcion("Receta")
                .cantidadProduccion(new BigDecimal("100")).productoId(pan.getId()).build());
        lineaHarina = formulaDetalleService.crear(FormulaDetalleRequest.builder().formulaId(formula.getId())
                .materiaPrimaId(harina.getId()).cantidad(new BigDecimal("4")).unidadMedida("kg").build());

        movimientoInventarioService.crear(MovimientoInventarioRequest.builder().materiaPrimaId(harina.getId())
                .tipo("ENTRADA").cantidad(new BigDecimal("50")).costoInicial(new BigDecimal("1.000"))
                .documento("FAC-DEF23").motivo("Compra de harina").build());
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private void harinaPorLote(String kg) throws Exception {
        formulaDetalleService.actualizar(lineaHarina.getId(), FormulaDetalleRequest.builder()
                .formulaId(formula.getId()).materiaPrimaId(harina.getId()).cantidad(new BigDecimal(kg))
                .unidadMedida("kg").build());
    }

    private ProduccionResponse orden(int lotes) throws Exception {
        return produccionService.crear(ProduccionRequest.builder().productoId(pan.getId())
                .formulaId(formula.getId()).cantidad(lotes).fechaPlanificada(LocalDate.now()).build());
    }

    private static void assertCantidad(String esperada, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperada).compareTo(real), "esperaba " + esperada + " y fue " + real);
    }

    @Test
    @DisplayName("DEF-23: la orden confirmada con la v2 descarga, previsualiza y costea con la v2 aunque la fórmula pase a v3")
    void ordenLigadaASuVersion() throws Exception {
        // Una orden usa la v1; la edición siguiente ya no la puede pisar y abre la v2 (5 kg por lote).
        produccionService.cambiarEstado(orden(1).getId(), "CANCELADO");
        harinaPorLote("5");

        ProduccionResponse confirmada = orden(2);
        assertEquals(2, confirmada.getFormulaVersion());

        // Después de confirmar: v3 con 6 kg de harina por lote y 120 piezas por lote.
        harinaPorLote("6");
        formulaService.actualizar(formula.getId(), FormulaRequest.builder().nombre("Pan DEF23 base")
                .descripcion("Receta").cantidadProduccion(new BigDecimal("120")).productoId(pan.getId()).build());
        assertEquals(3, formulaVersionRepository.findFirstByFormulaIdOrderByVersionDesc(formula.getId())
                .orElseThrow().getVersion());

        // Lo planificado, la vista previa y el costo siguen la v2.
        assertCantidad("200", produccionService.buscarPorId(confirmada.getId()).getCantidadPlanificada());
        ExplosionMaterialesResponse vista = produccionService.explosion(confirmada.getId());
        assertCantidad("10", vista.getInsumos().get(0).getCantidadRequerida());
        assertCantidad("200", vista.getCantidadAProducir());
        CostoUnitarioResponse costo = produccionService.costo(confirmada.getId());
        assertCantidad("5", costo.getCostoTotal());          // 5 kg x $1.00 por lote
        assertCantidad("0.05", costo.getCostoUnitario());    // entre 100 piezas

        produccionService.cambiarEstado(confirmada.getId(), "PRODUCION");
        ProduccionResponse terminada = produccionService.cambiarEstado(confirmada.getId(), "TERMINADO", null);

        // Descarga 2 lotes x 5 kg = 10 kg (la v3 habría descargado 12) y entran 200 piezas (no 240).
        assertCantidad("40", inventarioSucursalService.existenciaMateria(harina.getId()));
        assertCantidad("200", inventarioSucursalService.existenciaProducto(pan.getId()));
        assertCantidad("200", terminada.getCantidadPlanificada());
        assertCantidad("0", terminada.getMermaProceso());

        // RD-02 explica la orden con la misma v2.
        List<Map<String, Object>> filas = rd02.consultar(new ParametrosReporte(
                Map.of("numero", confirmada.getId()))).filas();
        assertEquals("Cantidad planificada: 200 pieza (2 lotes × 100)", filas.get(3).get("concepto"));
        Map<String, Object> harinaFila = filas.stream().filter(f -> "Harina DEF23".equals(f.get("concepto")))
                .findFirst().orElseThrow();
        assertCantidad("10", (BigDecimal) harinaFila.get("teorica"));
        assertCantidad("10", (BigDecimal) harinaFila.get("consumida"));
    }

    @Test
    @DisplayName("HU-21: entra lo planificado, sale la diferencia como MERMA_PROCESO y lo que salió absorbe su costo")
    void mermaDeProcesoEnElKardex() throws Exception {
        harinaPorLote("5");
        ProduccionResponse confirmada = orden(2);

        ProduccionResponse terminada = produccionService.cambiarEstado(confirmada.getId(), "TERMINADO",
                new BigDecimal("190"));

        assertCantidad("190", terminada.getCantidadObtenida());
        assertCantidad("10", terminada.getMermaProceso());
        assertCantidad("200", terminada.getCantidadPlanificada());
        assertCantidad("190", inventarioSucursalService.existenciaProducto(pan.getId()));

        List<MovimientoProducto> producto = movimientoProductoRepository.findByIdProducto(pan.getId()).stream()
                .sorted(Comparator.comparing(MovimientoProducto::getId)).toList();
        assertEquals(2, producto.size());
        MovimientoProducto entrada = producto.get(0);
        assertEquals("ENTRADA", entrada.getTipo());
        assertEquals(MovimientoInventarioService.PRODUCCION, entrada.getClase());
        assertCantidad("200", entrada.getCantidad());
        assertEquals("Produccion #" + confirmada.getId(), entrada.getMotivo());
        MovimientoProducto merma = producto.get(1);
        assertEquals("SALIDA", merma.getTipo());
        assertEquals(MovimientoInventarioService.MERMA_PROCESO, merma.getClase());
        assertCantidad("10", merma.getCantidad());
        // $10 de harina entre las 190 piezas que salieron: $0.0526 -> 0.053 con la escala de la columna.
        assertCantidad("0.053", merma.getCostoFinal().setScale(3, java.math.RoundingMode.HALF_UP));

        List<MovimientoInventario> insumos = movimientoInventarioRepository.findByMateriaPrima(harina.getId());
        MovimientoInventario descarga = insumos.stream().filter(m -> "SALIDA".equals(m.getTipo())).findFirst()
                .orElseThrow();
        assertEquals(MovimientoInventarioService.PRODUCCION, descarga.getClase());
        assertCantidad("10", descarga.getCantidad());

        // RD-02: lo producido es lo obtenido, no la entrada de lo planificado.
        List<Map<String, Object>> filas = rd02.consultar(new ParametrosReporte(
                Map.of("numero", confirmada.getId()))).filas();
        assertEquals("Cantidad producida: 190 pieza", filas.get(4).get("concepto"));
        assertEquals("Rendimiento: 95.00 % (producida frente a planificada)", filas.get(5).get("concepto"));
    }
}
