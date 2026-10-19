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
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.TrasladoLineaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.TrasladoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoProductoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TrasladoResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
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

/** HU-61 contra PostgreSQL real: existencias por sucursal, disponibilidad, kardex y traslados. */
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
    @Autowired
    private TrasladoService trasladoService;

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private Sucursal principal;
    private Sucursal norte;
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
        norte = sucursalRepository.save(Sucursal.builder().nombre("Norte IT").codigo("NIT").build());

        Categoria panes = categoriaRepository.save(Categoria.builder().nombre("Panes IT").build());
        pan = productoService.crear(ProductoRequest.builder().codigo("it-pan-1").nombre("Pan IT")
                .precio(new BigDecimal("0.25")).categoriaId(panes.getId()).unidadVenta("unidad")
                .especialidad(Especialidad.BOCADILLOS).build());
        harina = materiaPrimaService.crear(MateriaPrimaRequest.builder().nombre("Harina traslado IT")
                .descripcion("d").unidadMedida("kg").precio(BigDecimal.ONE).build());
    }

    private void entradaHarina(Sucursal sucursal, String cantidad, String costo) throws Exception {
        movimientoService.crear(MovimientoInventarioRequest.builder()
                .materiaPrimaId(harina.getId()).sucursalId(sucursal.getId()).tipo("ENTRADA")
                .cantidad(new BigDecimal(cantidad)).costoInicial(new BigDecimal(costo))
                .documento("FAC-IT").motivo("carga inicial").build());
    }

    private void entradaPan(Sucursal sucursal, String cantidad) throws Exception {
        movimientoService.crear(MovimientoProductoRequest.builder()
                .productoId(pan.getId()).sucursalId(sucursal.getId()).tipo("ENTRADA")
                .cantidad(new BigDecimal(cantidad)).costoInicial(new BigDecimal("0.10")).build());
    }

    private BigDecimal existenciaHarina(Sucursal sucursal) {
        return inventarioSucursalService.existenciaMateria(harina.getId(), sucursal.getId());
    }

    @Test
    @DisplayName("un articulo nuevo abre su inventario en todas las sucursales activas, una fila por sucursal")
    void articuloNuevoAbreEnTodasLasSucursales() {
        List<InventarioMateriaPrima> filas =
                inventarioMateriaPrimaRepository.findByMateriaPrimaIdOrderBySucursalIdAsc(harina.getId());

        // Principal + Norte IT (creada antes del articulo)
        assertTrue(filas.stream().anyMatch(f -> f.getSucursal().getId().equals(principal.getId())));
        assertTrue(filas.stream().anyMatch(f -> f.getSucursal().getId().equals(norte.getId())));
        assertEquals(sucursalRepository.countByActivoTrue(), filas.size());
    }

    @Test
    @DisplayName("la unicidad es por (articulo, sucursal): no se repite la fila de una sucursal")
    void unicidadPorSucursal() {
        inventarioMateriaPrimaRepository.flush();

        assertThrows(DataIntegrityViolationException.class, () -> {
            inventarioMateriaPrimaRepository.saveAndFlush(InventarioMateriaPrima.builder()
                    .materiaPrima(materiaPrimaRepository.findById(harina.getId()).orElseThrow())
                    .sucursal(principal).build());
        });
    }

    @Test
    @DisplayName("una sucursal creada despues completa en cero lo que le falta al consultarla")
    void sucursalNuevaSeCompleta() {
        Sucursal sur = sucursalRepository.save(Sucursal.builder().nombre("Sur IT").codigo("SIT").build());
        assertTrue(inventarioMateriaPrimaRepository
                .findByMateriaPrimaIdAndSucursalId(harina.getId(), sur.getId()).isEmpty());

        List<InventarioMateriaPrimaResponse> existencias = inventarioMateriaPrimaService.listar(sur.getId());

        assertTrue(existencias.stream().anyMatch(e -> e.getMateriaPrimaId().equals(harina.getId())
                && e.getCantidad().signum() == 0 && sur.getId().equals(e.getSucursalId())));
    }

    @Test
    @DisplayName("el total del negocio es la suma de las sucursales")
    void totalEsLaSuma() throws Exception {
        entradaHarina(principal, "10", "1.00");
        entradaHarina(norte, "4", "1.00");

        InventarioMateriaPrimaResponse total = inventarioMateriaPrimaService
                .buscarPorMateriaPrima(harina.getId(), null);
        InventarioMateriaPrimaResponse soloNorte = inventarioMateriaPrimaService
                .buscarPorMateriaPrima(harina.getId(), norte.getId());

        assertEquals(0, new BigDecimal("14").compareTo(total.getCantidad()));
        assertEquals(0, new BigDecimal("4").compareTo(soloNorte.getCantidad()));
    }

    @Test
    @DisplayName("la disponibilidad del producto depende de la sucursal consultada")
    void disponibilidadPorSucursal() throws Exception {
        entradaPan(principal, "30");

        ProductoResponse enLinea = productoService.buscarPorId(pan.getId());
        ProductoResponse enPrincipal = productoService.buscarPorId(pan.getId(), principal.getId());
        ProductoResponse enNorte = productoService.buscarPorId(pan.getId(), norte.getId());
        ProductoResponse total = productoService.buscarPorId(pan.getId(), null);

        assertEquals(30, enPrincipal.getDisponible());
        assertFalse(enPrincipal.getAgotado());
        assertEquals(0, enNorte.getDisponible());
        assertTrue(enNorte.getAgotado());
        assertEquals(30, total.getDisponible());
        // la tienda en linea la atiende la sucursal activa mas antigua
        assertEquals(principal.getId(), enLinea.getSucursalId());
        assertEquals(30, enLinea.getDisponible());
    }

    @Test
    @DisplayName("un traslado mueve la existencia, conserva el costo y aparece en el kardex de ambas sucursales")
    void trasladoFeliz() throws Exception {
        entradaHarina(principal, "10", "1.50");
        entradaPan(principal, "20");

        TrasladoResponse traslado = trasladoService.registrar(TrasladoRequest.builder()
                .sucursalOrigenId(principal.getId()).sucursalDestinoId(norte.getId()).nota("Reposicion")
                .lineas(List.of(
                        TrasladoLineaRequest.builder().materiaPrimaId(harina.getId())
                                .cantidad(new BigDecimal("4")).build(),
                        TrasladoLineaRequest.builder().productoId(pan.getId())
                                .cantidad(new BigDecimal("5")).build()))
                .build(), null);

        assertTrue(traslado.getDocumento().matches("TRA-\\d{6}"), traslado.getDocumento());
        assertEquals(2, traslado.getLineas().size());
        assertEquals(0, new BigDecimal("6").compareTo(existenciaHarina(principal)));
        assertEquals(0, new BigDecimal("4").compareTo(existenciaHarina(norte)));
        assertEquals(15, productoService.buscarPorId(pan.getId(), principal.getId()).getDisponible());
        assertEquals(5, productoService.buscarPorId(pan.getId(), norte.getId()).getDisponible());
        // el negocio sigue teniendo lo mismo
        assertEquals(20, productoService.buscarPorId(pan.getId(), null).getDisponible());

        List<MovimientoInventarioResponse> kardexOrigen =
                movimientoService.listarPorMateriaPrima(harina.getId(), principal.getId());
        List<MovimientoInventarioResponse> kardexDestino =
                movimientoService.listarPorMateriaPrima(harina.getId(), norte.getId());

        MovimientoInventarioResponse salida = kardexOrigen.stream()
                .filter(m -> traslado.getDocumento().equals(m.getDocumento())).findFirst().orElseThrow();
        MovimientoInventarioResponse entrada = kardexDestino.stream()
                .filter(m -> traslado.getDocumento().equals(m.getDocumento())).findFirst().orElseThrow();
        assertEquals("SALIDA", salida.getTipo());
        assertEquals("ENTRADA", entrada.getTipo());
        assertEquals(principal.getId(), salida.getSucursalId());
        assertEquals(norte.getId(), entrada.getSucursalId());
        // mismo costo: el promedio del origen
        assertEquals(0, new BigDecimal("1.50").compareTo(salida.getCostoFinal()));
        assertEquals(0, new BigDecimal("1.50").compareTo(entrada.getCostoFinal()));

        List<MovimientoProductoResponse> kardexPan = movimientoService.buscarPorIdProducto(pan.getId(), norte.getId());
        assertTrue(kardexPan.stream().anyMatch(m -> traslado.getDocumento().equals(m.getDocumento())
                && "ENTRADA".equals(m.getTipo())));

        assertEquals(1, trasladoService.listar(norte.getId()).size());
        assertEquals(2, trasladoService.buscarPorId(traslado.getId()).getLineas().size());
    }

    @Test
    @DisplayName("un traslado que dejaria el origen en negativo se rechaza y no mueve nada")
    void trasladoNoDejaNegativo() throws Exception {
        entradaHarina(principal, "3", "1.00");

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> trasladoService.registrar(TrasladoRequest.builder()
                        .sucursalOrigenId(principal.getId()).sucursalDestinoId(norte.getId())
                        .lineas(List.of(
                                TrasladoLineaRequest.builder().materiaPrimaId(harina.getId())
                                        .cantidad(new BigDecimal("5")).build(),
                                TrasladoLineaRequest.builder().productoId(pan.getId())
                                        .cantidad(new BigDecimal("1")).build()))
                        .build(), null));

        assertTrue(error.getMessage().contains("Harina traslado IT (disponible 3 kg, requerido 5 kg)"),
                error.getMessage());
        assertTrue(error.getMessage().contains("Pan IT (disponible 0, requerido 1)"), error.getMessage());
        assertEquals(0, new BigDecimal("3").compareTo(existenciaHarina(principal)));
        assertEquals(0, existenciaHarina(norte).signum());
        assertEquals(0, trasladoService.listar(norte.getId()).size());
    }

    @Test
    @DisplayName("el origen y el destino de un traslado deben ser distintos")
    void trasladoMismaSucursal() {
        assertThrows(SolicitudInvalidaException.class, () -> trasladoService.registrar(TrasladoRequest.builder()
                .sucursalOrigenId(principal.getId()).sucursalDestinoId(principal.getId())
                .lineas(List.of(TrasladoLineaRequest.builder().materiaPrimaId(harina.getId())
                        .cantidad(BigDecimal.ONE).build()))
                .build(), null));
    }

    @Test
    @DisplayName("el costo promedio del destino pondera lo trasladado con lo que ya tenia")
    void destinoPromediaElCosto() throws Exception {
        entradaHarina(principal, "10", "2.00");
        entradaHarina(norte, "10", "1.00");

        trasladoService.registrar(TrasladoRequest.builder()
                .sucursalOrigenId(principal.getId()).sucursalDestinoId(norte.getId())
                .lineas(List.of(TrasladoLineaRequest.builder().materiaPrimaId(harina.getId())
                        .cantidad(new BigDecimal("10")).build()))
                .build(), null);

        MateriaPrima materia = materiaPrimaRepository.findById(harina.getId()).orElseThrow();
        Integer inventarioNorte = inventarioSucursalService.materiaEn(materia, norte).getId();
        // 10 a 1.00 + 10 a 2.00 = 1.50 de promedio en Norte
        assertEquals(0, new BigDecimal("1.50").compareTo(movimientoService.costoVigenteMateria(inventarioNorte)));
    }
}
