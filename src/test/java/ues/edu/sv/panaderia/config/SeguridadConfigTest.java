package ues.edu.sv.panaderia.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ues.edu.sv.panaderia.service.OfertaCatalogoService;
import ues.edu.sv.panaderia.service.LiquidacionService;
import ues.edu.sv.panaderia.service.TurnoCajaService;
import ues.edu.sv.panaderia.control.OfertaCatalogoController;
import ues.edu.sv.panaderia.control.LiquidacionController;
import ues.edu.sv.panaderia.control.TurnoCajaController;
import ues.edu.sv.panaderia.control.CategoriaController;
import ues.edu.sv.panaderia.control.ComboController;
import ues.edu.sv.panaderia.control.CompraController;
import ues.edu.sv.panaderia.control.EmpresaController;
import ues.edu.sv.panaderia.control.FormulaController;
import ues.edu.sv.panaderia.control.InventarioController;
import ues.edu.sv.panaderia.control.MateriaPrimaController;
import ues.edu.sv.panaderia.control.ProductoController;
import ues.edu.sv.panaderia.control.ProveedorController;
import ues.edu.sv.panaderia.control.ReporteController;
import ues.edu.sv.panaderia.control.RolController;
import ues.edu.sv.panaderia.control.SucursalController;
import ues.edu.sv.panaderia.control.UsuarioController;
import ues.edu.sv.panaderia.control.VentaController;
import ues.edu.sv.panaderia.service.CategoriaService;
import ues.edu.sv.panaderia.service.ComboService;
import ues.edu.sv.panaderia.service.CompraService;
import ues.edu.sv.panaderia.service.CostoFormulaService;
import ues.edu.sv.panaderia.service.EmpresaService;
import ues.edu.sv.panaderia.service.ExplosionMaterialesService;
import ues.edu.sv.panaderia.service.FormulaService;
import ues.edu.sv.panaderia.service.InventarioMateriaPrimaService;
import ues.edu.sv.panaderia.service.InventarioProductoService;
import ues.edu.sv.panaderia.service.MateriaPrimaService;
import ues.edu.sv.panaderia.service.ProductoService;
import ues.edu.sv.panaderia.service.ProveedorService;
import ues.edu.sv.panaderia.service.RolService;
import ues.edu.sv.panaderia.service.SesionService;
import ues.edu.sv.panaderia.service.SucursalService;
import ues.edu.sv.panaderia.service.UsuarioService;
import ues.edu.sv.panaderia.service.VentaService;
import ues.edu.sv.panaderia.reportes.ReporteService;
import ues.edu.sv.panaderia.reportes.ReportesProperties;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        ProductoController.class, UsuarioController.class, VentaController.class,
        FormulaController.class, MateriaPrimaController.class, RolController.class,
        EmpresaController.class, SucursalController.class,
        CompraController.class, ProveedorController.class, InventarioController.class,
        CategoriaController.class, ComboController.class, ReporteController.class,
        TurnoCajaController.class, ues.edu.sv.panaderia.control.CajaController.class, LiquidacionController.class, OfertaCatalogoController.class,
        ues.edu.sv.panaderia.control.InventarioInsumosController.class,
        ues.edu.sv.panaderia.control.TomaFisicaController.class,
        ues.edu.sv.panaderia.control.VentaConsultasController.class,
        ues.edu.sv.panaderia.control.CuentaClienteController.class,
        ues.edu.sv.panaderia.control.PrecioProductoController.class
})
@Import(SeguridadConfig.class)
@EnableConfigurationProperties(SeguridadProperties.class)
@TestPropertySource(properties = {
        "app.seguridad.jwt-secreto=secreto-de-prueba-con-mas-de-32-caracteres",
        "app.url-frontend=http://localhost:4200"
})
class SeguridadConfigTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ProductoService productoService;

    @MockitoBean
    private ues.edu.sv.panaderia.service.CajaService cajaService;

    @MockitoBean
    private ues.edu.sv.panaderia.service.FormulaVersionService formulaVersionService;

    @MockitoBean
    private ues.edu.sv.panaderia.service.InventarioInsumosService inventarioInsumosService;

    @MockitoBean
    private ues.edu.sv.panaderia.service.TomaFisicaService tomaFisicaService;

    @MockitoBean
    private UsuarioService usuarioService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private VentaService ventaService;

    @MockitoBean
    private FormulaService formulaService;

    @MockitoBean
    private CostoFormulaService costoFormulaService;

    @MockitoBean
    private ExplosionMaterialesService explosionMaterialesService;

    @MockitoBean
    private MateriaPrimaService materiaPrimaService;

    @MockitoBean
    private RolService rolService;

    @MockitoBean
    private EmpresaService empresaService;

    @MockitoBean
    private SucursalService sucursalService;

    @MockitoBean
    private CompraService compraService;

    @MockitoBean
    private ProveedorService proveedorService;

    @MockitoBean
    private InventarioMateriaPrimaService inventarioMateriaPrimaService;

    @MockitoBean
    private InventarioProductoService inventarioProductoService;

    @MockitoBean
    private CategoriaService categoriaService;

    @MockitoBean
    private ComboService comboService;

    @MockitoBean
    private ReporteService reporteService;

    @MockitoBean
    private TurnoCajaService turnoCajaService;

    @MockitoBean
    private LiquidacionService liquidacionService;

    @MockitoBean
    private OfertaCatalogoService ofertaCatalogoService;

    @MockitoBean
    private ReportesProperties reportesProperties;

    @MockitoBean
    private ues.edu.sv.panaderia.service.ConsultasVentaService consultasVentaService;

    @MockitoBean
    private ues.edu.sv.panaderia.service.AnulacionVentaService anulacionVentaService;

    @MockitoBean
    private ues.edu.sv.panaderia.service.CuentaClienteService cuentaClienteService;

    @MockitoBean
    private ues.edu.sv.panaderia.service.PrecioProductoService precioProductoService;

    @MockitoBean
    private ues.edu.sv.panaderia.service.HistorialVentasService historialVentasService;

    @BeforeEach
    void reportesSimulados() {
        ReporteService.Archivo archivo = new ReporteService.Archivo("r.bin", "application/octet-stream", new byte[]{1});
        when(reporteService.exportarPdf(any(), any(), any())).thenReturn(archivo);
        when(reporteService.exportarXlsx(any(), any(), any())).thenReturn(archivo);
    }

    private MockHttpServletRequestBuilder como(String rol, String metodo, String ruta) {
        MockHttpServletRequestBuilder solicitud = request(HttpMethod.valueOf(metodo), ruta)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"lineas\":[{\"productoId\":1,\"cantidad\":1}]}");

        return "ANONIMO".equals(rol)
                ? solicitud
                : solicitud.with(jwt()
                        .jwt(token -> token.subject("1").claim(SeguridadConfig.CLAIM_ROL, rol))
                        .authorities(new SimpleGrantedAuthority("ROLE_" + rol)));
    }

    @ParameterizedTest(name = "{0} {1} {2} -> {3}")
    @DisplayName("cada rol accede solo a lo que le corresponde")
    @CsvSource({
            "ANONIMO,         GET,   /productos,           200",
            "CAJERO,          GET,   /materias-primas/1/existencia, 200",
            "CAJERO,          GET,   /materias-primas/1/kardex, 403",
            "BODEGUERO,       GET,   /materias-primas/1/kardex, 200",
            "BODEGUERO,       GET,   /materias-primas/alertas-reorden, 200",
            "BODEGUERO,       GET,   /tomas-fisicas,       200",
            "JEFE_PRODUCCION, POST,  /tomas-fisicas,       403",
            "JEFE_PRODUCCION, GET,   /formulas/1/versiones, 200",
            "CAJERO,          GET,   /ventas/cliente?correo=a@b.c, 200",
            "BODEGUERO,       GET,   /ventas/cliente?correo=a@b.c, 403",
            "CLIENTE,         POST,  /ventas/1/anular,     403",
            "DESPACHADOR,     GET,   /ventas/sugerencia-produccion, 200",
            "CAJERO,          GET,   /ventas/sugerencia-produccion, 403",
            "CAJERO,          GET,   /tablero,             403",
            "ADMINISTRADOR,   GET,   /tablero,             200",
            "CLIENTE,         GET,   /mi-cuenta/direcciones, 200",
            "ADMINISTRADOR,   GET,   /productos/1/precios, 200",
            "JEFE_PRODUCCION, GET,   /productos/1/precios, 200",
            "CAJERO,          GET,   /productos/1/precios, 403",
            "CLIENTE,         GET,   /productos/1/precios, 403",
            "ANONIMO,         GET,   /productos/1/precios, 401",
            "ANONIMO,         GET,   /productos/1,         200",
            "ANONIMO,         GET,   /ventas/pedidos,      401",
            "ANONIMO,         GET,   /usuarios,            401",
            "ANONIMO,         POST,  /usuarios/login/google, 422",
            "CLIENTE,         GET,   /usuarios,            403",
            "CLIENTE,         POST,  /ventas/pedido,       201",
            "CLIENTE,         GET,   /ventas/mis-pedidos,  200",
            "CLIENTE,         POST,  /ventas/mostrador,    403",
            "CLIENTE,         GET,   /ventas/pedidos,      403",
            "CAJERO,          POST,  /ventas/mostrador,    201",
            "CAJERO,          POST,  /ventas/cotizar,      200",
            "CLIENTE,         POST,  /ventas/cotizar,      200",
            "DESPACHADOR,     POST,  /ventas/cotizar,      200",
            "ANONIMO,         POST,  /ventas/cotizar,      200",
            "ANONIMO,         GET,   /ventas/seguimiento?numero=1&correo=a@b.com, 200",
            "ANONIMO,         GET,   /ventas/seguimiento,  400",
            "DESPACHADOR,     PATCH, /ventas/1/avanzar,    200",
            "CLIENTE,         PATCH, /ventas/1/avanzar,    403",
            "CAJERO,          GET,   /ventas/mas-vendidos, 200",
            "CLIENTE,         GET,   /ventas/mas-vendidos, 403",
            "CAJERO,          GET,   /turnos/actual,       204",
            "CAJERO,          POST,  /turnos/abrir,        422",
            "ADMINISTRADOR,   GET,   /turnos,              200",
            "CLIENTE,         GET,   /turnos/actual,       403",
            "DESPACHADOR,     POST,  /turnos/abrir,        403",
            "ANONIMO,         GET,   /turnos/actual,       401",
            "CAJERO,          GET,   /turnos/cajas,        200",
            "ADMINISTRADOR,   GET,   /turnos/cajas,        200",
            "AUDITOR,         GET,   /turnos/cajas,        200",
            "AUDITOR,         GET,   /turnos,              403",
            "AUDITOR,         POST,  /turnos/1/cerrar,     403",
            "CLIENTE,         GET,   /turnos/cajas,        403",
            "ANONIMO,         GET,   /turnos/cajas,        401",
            "ADMINISTRADOR,   GET,   /cajas,               200",
            "ADMINISTRADOR,   PATCH, /cajas/1/desactivar,  200",
            "CAJERO,          GET,   /cajas,               403",
            "CAJERO,          POST,  /cajas,               403",
            "AUDITOR,         PATCH, /cajas/1/activar,     403",
            "ANONIMO,         GET,   /cajas,               401",
            "CAJERO,          GET,   /turnos/cajeros,      200",
            "AUDITOR,         GET,   /turnos/cajeros,      200",
            "AUDITOR,         GET,   /turnos/historial,    200",
            "CAJERO,          GET,   /turnos/historial,    200",
            "CLIENTE,         GET,   /turnos/historial,    403",
            "ANONIMO,         GET,   /turnos/historial,    401",
            "AUDITOR,         GET,   /turnos/1/ventas,     200",
            "DESPACHADOR,     GET,   /turnos/1/ventas,     403",
            "AUDITOR,         POST,  /turnos/abrir,        403",
            "AUDITOR,         GET,   /ventas/historial,    200",
            "CAJERO,          GET,   /ventas/historial,    200",
            "DESPACHADOR,     GET,   /ventas/historial,    200",
            "BODEGUERO,       GET,   /ventas/historial,    403",
            "CLIENTE,         GET,   /ventas/historial,    403",
            "ANONIMO,         GET,   /ventas/historial,    401",
            "AUDITOR,         GET,   /ventas/1/consulta,   200",
            "CAJERO,          POST,  /turnos/1/cambiar-cajero, 422",
            "DESPACHADOR,     POST,  /turnos/1/cambiar-cajero, 403",
            "ANONIMO,         POST,  /turnos/1/cambiar-cajero, 401",
            "ADMINISTRADOR,   GET,   /liquidaciones,       200",
            "ADMINISTRADOR,   POST,  /liquidaciones,       422",
            "CAJERO,          GET,   /liquidaciones,       403",
            "JEFE_PRODUCCION, POST,  /liquidaciones,       403",
            "ANONIMO,         GET,   /productos/ofertas,   200",
            "CAJERO,          GET,   /productos/ofertas,   200",
            "CAJERO,          GET,   /ventas/corte,        200",
            "CAJERO,          GET,   /ventas/pedidos,      200",
            "CAJERO,          POST,  /ventas/pedido,       403",
            "CAJERO,          GET,   /materias-primas,     403",
            "DESPACHADOR,     GET,   /ventas/pedidos,      200",
            "DESPACHADOR,     GET,   /ventas/corte,        403",
            "BODEGUERO,       GET,   /materias-primas,     200",
            "BODEGUERO,       GET,   /formulas,            403",
            "JEFE_PRODUCCION, GET,   /formulas,            200",
            "JEFE_PRODUCCION, GET,   /materias-primas,     200",
            "JEFE_PRODUCCION, POST,  /productos,           403",
            "JEFE_PRODUCCION, GET,   /roles,               403",
            "BODEGUERO,       GET,   /proveedores,         200",
            "BODEGUERO,       GET,   /compras,             200",
            "BODEGUERO,       POST,  /compras,             422",
            "BODEGUERO,       POST,  /proveedores,         422",
            "JEFE_PRODUCCION, GET,   /compras,             200",
            "JEFE_PRODUCCION, GET,   /proveedores,         200",
            "JEFE_PRODUCCION, POST,  /compras,             403",
            "JEFE_PRODUCCION, PUT,   /proveedores/1,       403",
            "JEFE_PRODUCCION, DELETE, /proveedores/1,      403",
            "CAJERO,          GET,   /compras,             403",
            "CLIENTE,         GET,   /proveedores,         403",
            "ANONIMO,         GET,   /compras,             401",
            "ADMINISTRADOR,   POST,  /compras,             422",
            "ADMINISTRADOR,   GET,   /usuarios,            200",
            "ADMINISTRADOR,   GET,   /roles,               200",
            "ADMINISTRADOR,   GET,   /ventas/corte,        200",
            "ANONIMO,         GET,   /empresa,             200",
            "CAJERO,          GET,   /empresa,             200",
            "ANONIMO,         PUT,   /empresa,             401",
            "CAJERO,          PUT,   /empresa,             403",
            "JEFE_PRODUCCION, PUT,   /empresa,             403",
            "CLIENTE,         POST,  /empresa/logo,        403",
            "CAJERO,          DELETE, /empresa/logo,       403",
            "ADMINISTRADOR,   PUT,   /empresa,             422",
            "ADMINISTRADOR,   GET,   /ventas,              200",
            "CAJERO,          GET,   /ventas,              403",
            "ANONIMO,         GET,   /sucursales/mi-sucursal, 401",
            "CLIENTE,         GET,   /sucursales/mi-sucursal, 403",
            "CAJERO,          GET,   /sucursales/mi-sucursal, 200",
            "DESPACHADOR,     GET,   /sucursales/mi-sucursal, 200",
            "ADMINISTRADOR,   GET,   /sucursales/mi-sucursal, 200",
            "CAJERO,          GET,   /sucursales,          403",
            "CAJERO,          GET,   /sucursales/1,        403",
            "CAJERO,          DELETE, /sucursales/1/cajas/1, 403",
            "ADMINISTRADOR,   GET,   /sucursales,          404",
            "ADMINISTRADOR,   POST,  /sucursales,          404",
            "ADMINISTRADOR,   GET,   /sucursales/1,        404",
            "ADMINISTRADOR,   PUT,   /sucursales/1,        404",
            "ADMINISTRADOR,   DELETE, /sucursales/1,       404",
            "ADMINISTRADOR,   GET,   /sucursales/1/cajas,  404",
            "ADMINISTRADOR,   POST,  /sucursales/1/cajas,  404",
            "ADMINISTRADOR,   GET,   /sucursales/1/usuarios, 404",
            "ADMINISTRADOR,   GET,   /traslados,           404",
            "ADMINISTRADOR,   POST,  /traslados,           404",
            "ADMINISTRADOR,   GET,   /traslados/1,         404",
            "BODEGUERO,       GET,   /traslados,           403",
            "BODEGUERO,       POST,  /traslados,           403",
            "JEFE_PRODUCCION, GET,   /traslados/1,         403",
            "ANONIMO,         GET,   /traslados,           401",
            "ADMINISTRADOR,   GET,   /inventarios/sucursales, 404",
            "BODEGUERO,       GET,   /inventarios/sucursales, 404",
            "BODEGUERO,       GET,   /inventarios/materia-prima, 200",
            "ANONIMO,         PATCH, /productos/1/canales, 401",
            "CLIENTE,         PATCH, /productos/1/canales, 403",
            "CAJERO,          PATCH, /productos/1/canales, 403",
            "BODEGUERO,       PATCH, /productos/1/canales, 403",
            "DESPACHADOR,     PATCH, /productos/1/canales, 403",
            "JEFE_PRODUCCION, PATCH, /productos/1/canales, 422",
            "ADMINISTRADOR,   PATCH, /productos/1/canales, 422",
            "ANONIMO,         GET,   /productos/activos,   200",
            "CLIENTE,         GET,   /productos/activos,   200",
            "ANONIMO,         GET,   /productos/activos?canal=POS, 403",
            "CLIENTE,         GET,   /productos/activos?canal=POS, 403",
            "CAJERO,          GET,   /productos/activos?canal=POS, 200",
            "ADMINISTRADOR,   GET,   /productos/activos?canal=POS, 200",
            "ANONIMO,         GET,   /productos/activos?canal=TIENDA, 200",
            "ANONIMO,         GET,   /combos/pos,          401",
            "CLIENTE,         GET,   /combos/pos,          403",
            "JEFE_PRODUCCION, GET,   /combos/pos,          403",
            "BODEGUERO,       GET,   /combos/pos,          403",
            "DESPACHADOR,     GET,   /combos/pos,          403",
            "CAJERO,          GET,   /combos/pos,          200",
            "ADMINISTRADOR,   GET,   /combos/pos,          200",
            "ANONIMO,         GET,   /combos/activos,      200",
            "CAJERO,          POST,  /combos,              403",
            "ANONIMO,         GET,   /categorias,          200",
            "ANONIMO,         POST,  /categorias,          401",
            "CLIENTE,         POST,  /categorias,          403",
            "CAJERO,          POST,  /categorias,          403",
            "BODEGUERO,       POST,  /categorias,          403",
            "JEFE_PRODUCCION, POST,  /categorias,          422",
            "ADMINISTRADOR,   POST,  /categorias,          422",
            "CAJERO,          PUT,   /categorias/1,        403",
            "JEFE_PRODUCCION, PUT,   /categorias/1,        422",
            "CAJERO,          DELETE, /categorias/1,       403",
            "JEFE_PRODUCCION, DELETE, /categorias/1,       204",
            "ADMINISTRADOR,   DELETE, /categorias/1,       204",
            "ANONIMO,         PATCH, /categorias/1/activar, 401",
            "CAJERO,          PATCH, /categorias/1/activar, 403",
            "DESPACHADOR,     PATCH, /categorias/1/activar, 403",
            "JEFE_PRODUCCION, PATCH, /categorias/1/activar, 200",
            "ADMINISTRADOR,   PATCH, /categorias/1/activar, 200",
            "ANONIMO,         GET,   /reportes,            401",
            "ANONIMO,         GET,   /reportes/RG-01,      401",
            "ANONIMO,         GET,   /reportes/RG-01/pdf,  401",
            "ADMINISTRADOR,   GET,   /reportes,            200",
            "ADMINISTRADOR,   GET,   /reportes/RG-01,      200",
            "ADMINISTRADOR,   GET,   /reportes/RG-01/pdf,  200",
            "ADMINISTRADOR,   GET,   /reportes/RG-01/xlsx, 200",
            "JEFE_PRODUCCION, GET,   /reportes,            200",
            "JEFE_PRODUCCION, GET,   /reportes/RG-01/pdf,  200",
            "JEFE_PRODUCCION, GET,   /reportes/RG-01/xlsx, 200",
            "CAJERO,          GET,   /reportes,            403",
            "CAJERO,          GET,   /reportes/RG-01,      403",
            "CAJERO,          GET,   /reportes/RG-01/pdf,  403",
            "CAJERO,          GET,   /reportes/RG-01/xlsx, 403",
            "BODEGUERO,       GET,   /reportes,            200",
            "BODEGUERO,       GET,   /reportes/RG-01/pdf,  200",
            "DESPACHADOR,     GET,   /reportes/RG-01,      200",
            "CLIENTE,         GET,   /reportes,            403",
            "CLIENTE,         GET,   /reportes/RG-01/xlsx, 403",
            "ADMINISTRADOR,   POST,  /reportes/RG-01,      405"
    })
    void matrizDePermisos(String rol, String metodo, String ruta, int esperado) throws Exception {
        mvc.perform(como(rol, metodo, ruta)).andExpect(status().is(esperado));
    }
}
