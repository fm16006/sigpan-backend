package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import ues.edu.sv.panaderia.config.CanalVenta;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.CanalesProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.ProductoMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    @Mock
    private LogService logService;

    @Mock
    private FormulaRepository formulaRepository;

    @Mock
    private ProduccionRepository produccionRepository;

    @Mock
    private MovimientoInventarioService movimientoInventarioService;

    @Mock
    private PrecioProductoService precioProductoService;


    private ProductoService service;
    private Categoria categoria;

    @BeforeEach
    void preparar() {
        // Sin sesion heredada de otra prueba: salvo que la prueba llame a conRol, la peticion es anonima.
        SecurityContextHolder.clearContext();
        service = new ProductoService(
                productoRepository,
                categoriaRepository,
                new ProductoMapper(),
                logService,
                new ObjectMapper().findAndRegisterModules(),
                formulaRepository,
                produccionRepository,
                movimientoInventarioService,
                inventarioSucursalService,
                precioProductoService
        );
        categoria = Categoria.builder().id(1).nombre("Pan").build();
        lenient().when(productoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(movimientoInventarioService.costoVigenteDelProducto(any()))
                .thenReturn(BigDecimal.ZERO);
    }

    @AfterEach
    void cerrarSesion() {
        SecurityContextHolder.clearContext();
    }

    /** Sesion con un rol; sin llamar a esto la peticion es anonima (el catalogo es publico). */
    private static void conRol(String rol) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "usuario", "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }

    @Test
    @DisplayName("No se puede crear un producto en una categoria desactivada")
    void crearEnCategoriaInactiva() {
        when(productoRepository.existsByCodigo("PAN-02")).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(
                Categoria.builder().id(1).nombre("Vieja").activo(false).build()));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.crear(solicitud("pan-02")));

        assertEquals("La categoría 'Vieja' está desactivada", error.getMessage());
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un producto conserva su categoria aunque se haya desactivado, pero no puede pasar a otra inactiva")
    void actualizarConCategoriaInactiva() throws Exception {
        Categoria vieja = Categoria.builder().id(1).nombre("Vieja").activo(false).build();
        Categoria otra = Categoria.builder().id(2).nombre("Otra").activo(false).build();
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(vieja).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(vieja));
        when(categoriaRepository.findById(2)).thenReturn(Optional.of(otra));

        service.actualizar(3, solicitud("PAN-03"), true);

        ProductoRequest haciaOtra = solicitud("PAN-03");
        haciaOtra.setCategoriaId(2);
        assertThrows(SolicitudInvalidaException.class, () -> service.actualizar(3, haciaOtra, true));
    }

    @Test
    @DisplayName("El codigo se normaliza a mayusculas y sin espacios al crear")
    void crearNormalizaCodigo() throws Exception {
        when(productoRepository.existsByCodigo("PAN-02")).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        service.crear(solicitud(" pan-02 "));

        ArgumentCaptor<Producto> guardado = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(guardado.capture());
        assertEquals("PAN-02", guardado.getValue().getCodigo());
    }

    @Test
    @DisplayName("Un codigo de producto ya existente responde 409 al crear")
    void codigoDuplicadoAlCrear() {
        when(productoRepository.existsByCodigo("PAN-01")).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> service.crear(solicitud("pan-01")));

        assertEquals("Ya existe un producto con el código PAN-01", error.getMessage());
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un codigo de otro producto responde 409 al actualizar")
    void codigoDuplicadoAlActualizar() {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(productoRepository.existsByCodigoAndIdNot("PAN-01", 3)).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> service.actualizar(3, solicitud("PAN-01"), true));

        assertEquals("Ya existe un producto con el código PAN-01", error.getMessage());
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Actualizar sin cambiar el codigo no lo compara contra si mismo")
    void actualizarConMismoCodigo() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(productoRepository.existsByCodigoAndIdNot(anyString(), eq(3))).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        service.actualizar(3, solicitud("PAN-03"), true);

        assertEquals("PAN-03", existente.getCodigo());
    }

    @Test
    @DisplayName("Cambiar el precio registra CAMBIO_PRECIO con el precio anterior y el nuevo")
    void cambioDePrecioSeRegistra() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(new BigDecimal("1.00")).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(productoRepository.existsByCodigoAndIdNot(anyString(), eq(3))).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        service.actualizar(3, solicitud("PAN-03"), true);

        verify(logService).registrarCambio(eq("CAMBIO_PRECIO"), anyString(),
                eq(new BigDecimal("1.00")), eq(new BigDecimal("0.25")));
    }

    @Test
    @DisplayName("Marcar un producto como exento de IVA queda en la bitacora con el valor anterior y el nuevo")
    void cambioDeExencionSeRegistra() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(new BigDecimal("0.25")).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(productoRepository.existsByCodigoAndIdNot(anyString(), eq(3))).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));
        ProductoRequest request = solicitud("PAN-03");
        request.setExentoIva(true);

        ProductoResponse respuesta = service.actualizar(3, request, true);

        assertEquals(true, respuesta.getExentoIva());
        verify(logService).registrarCambio(eq("ACTUALIZACION_INFORMACION"), anyString(), eq(false), eq(true));
    }

    @Test
    @DisplayName("Actualizar sin cambiar el precio no registra CAMBIO_PRECIO")
    void actualizarSinCambioDePrecioNoRegistra() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(new BigDecimal("0.25")).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(productoRepository.existsByCodigoAndIdNot(anyString(), eq(3))).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        service.actualizar(3, solicitud("PAN-03"), true);

        verify(logService, never()).registrarCambio(anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("Un producto nuevo sin tipo se crea como ELABORADO")
    void crearSinTipoEsElaborado() throws Exception {
        when(productoRepository.existsByCodigo("PAN-02")).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        ProductoResponse respuesta = service.crear(solicitud("pan-02"));

        assertEquals(TipoProducto.ELABORADO, respuesta.getTipo());
        assertNull(respuesta.getCostoPromedio());
    }

    @Test
    @DisplayName("Un producto de reventa se crea con su tipo y costo promedio en cero")
    void crearReventa() throws Exception {
        when(productoRepository.existsByCodigo("GAS-01")).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));
        conRol("ADMINISTRADOR");
        ProductoRequest request = solicitud("gas-01");
        request.setTipo(TipoProducto.REVENTA);

        ProductoResponse respuesta = service.crear(request);

        assertEquals(TipoProducto.REVENTA, respuesta.getTipo());
        assertEquals(0, BigDecimal.ZERO.compareTo(respuesta.getCostoPromedio()));
    }

    @Test
    @DisplayName("El costo de un producto de reventa es el promedio ponderado de sus compras")
    void reventaExponeCostoPromedio() {
        Producto reventa = Producto.builder().id(8).nombre("Gaseosa").tipo(TipoProducto.REVENTA)
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(8)).thenReturn(Optional.of(reventa));
        when(movimientoInventarioService.costoVigenteDelProducto(8)).thenReturn(new BigDecimal("0.6250"));
        conRol("JEFE_PRODUCCION");

        ProductoResponse respuesta = service.buscarPorId(8);

        assertEquals(new BigDecimal("0.6250"), respuesta.getCostoPromedio());
    }

    @Test
    @DisplayName("El costo de compra solo lo ven los roles con costos: anonimo, cliente, cajero y despachador no")
    void costoSoloParaRolesConCostos() {
        Producto reventa = Producto.builder().id(8).nombre("Gaseosa").tipo(TipoProducto.REVENTA)
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(8)).thenReturn(Optional.of(reventa));
        when(movimientoInventarioService.costoVigenteDelProducto(8)).thenReturn(new BigDecimal("0.6250"));

        assertNull(service.buscarPorId(8).getCostoPromedio(), "anonimo");
        for (String rol : List.of("CLIENTE", "CAJERO", "DESPACHADOR", "ANONYMOUS")) {
            conRol(rol);
            assertNull(service.buscarPorId(8).getCostoPromedio(), rol);
        }
        verify(movimientoInventarioService, never()).costoVigenteDelProducto(any());
        for (String rol : List.of("ADMINISTRADOR", "JEFE_PRODUCCION", "BODEGUERO", "AUDITOR")) {
            conRol(rol);
            assertEquals(new BigDecimal("0.6250"), service.buscarPorId(8).getCostoPromedio(), rol);
        }
    }

    @Test
    @DisplayName("El listado filtra por tipo")
    void listarFiltraPorTipo() {
        Producto elaborado = Producto.builder().id(1).nombre("Concha").categoria(categoria)
                .precio(BigDecimal.ONE).build();
        Producto reventa = Producto.builder().id(2).nombre("Gaseosa").tipo(TipoProducto.REVENTA)
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findAll()).thenReturn(java.util.List.of(elaborado, reventa));

        assertEquals(1, service.listar(TipoProducto.REVENTA).size());
        assertEquals("Gaseosa", service.listar(TipoProducto.REVENTA).get(0).getNombre());
        assertEquals(1, service.listar(TipoProducto.ELABORADO).size());
        assertEquals(2, service.listar().size());
    }

    @Test
    @DisplayName("El catalogo muestra la existencia de cada producto")
    void catalogoMuestraLaExistencia() {
        Producto pan = Producto.builder().id(1).nombre("Pan").categoria(categoria).precio(BigDecimal.ONE).build();
        Producto concha = Producto.builder().id(2).nombre("Concha").categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findAll()).thenReturn(java.util.List.of(pan, concha));
        when(inventarioSucursalService.existenciasProductos())
                .thenReturn(java.util.Map.of(1, new BigDecimal("12")));

        var respuestas = service.listar();

        assertEquals(12, respuestas.get(0).getDisponible());
        assertEquals(false, respuestas.get(0).getAgotado());
        assertEquals(0, respuestas.get(1).getDisponible());
        assertEquals(true, respuestas.get(1).getAgotado());
    }

    @Test
    @DisplayName("Un producto nuevo abre su inventario en las sucursales activas")
    void crearAbreInventarios() throws Exception {
        when(productoRepository.existsByCodigo("PAN-02")).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        service.crear(solicitud("pan-02"));

        verify(inventarioSucursalService).abrirInventarios(any(Producto.class));
    }

    @Test
    @DisplayName("Un producto con fórmula no puede pasar a reventa")
    void noPasaAReventaConFormula() {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(productoRepository.existsByCodigoAndIdNot(anyString(), eq(3))).thenReturn(false);
        when(formulaRepository.findByProductoId(3)).thenReturn(Optional.of(new Formula()));
        ProductoRequest request = solicitud("PAN-03");
        request.setTipo(TipoProducto.REVENTA);

        assertThrows(ConflictoException.class, () -> service.actualizar(3, request, true));

        assertEquals(TipoProducto.ELABORADO, existente.getTipo());
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Actualizar sin indicar el tipo conserva el actual")
    void actualizarSinTipoConservaElActual() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Gaseosa").tipo(TipoProducto.REVENTA)
                .categoria(categoria).precio(new BigDecimal("0.25")).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(productoRepository.existsByCodigoAndIdNot(anyString(), eq(3))).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        service.actualizar(3, solicitud("GAS-03"), true);

        assertEquals(TipoProducto.REVENTA, existente.getTipo());
    }

    @Test
    @DisplayName("Un producto nuevo queda habilitado en ambos canales si la solicitud no los indica")
    void crearHabilitaAmbosCanalesPorDefecto() throws Exception {
        when(productoRepository.existsByCodigo("PAN-02")).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        ProductoResponse respuesta = service.crear(solicitud("pan-02"));

        assertTrue(respuesta.getDisponiblePos());
        assertTrue(respuesta.getDisponibleTienda());
    }

    @Test
    @DisplayName("Crear acepta los canales indicados")
    void crearConCanales() throws Exception {
        when(productoRepository.existsByCodigo("PAN-02")).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));
        ProductoRequest request = solicitud("pan-02");
        request.setDisponiblePos(false);
        request.setDisponibleTienda(true);

        ProductoResponse respuesta = service.crear(request);

        assertFalse(respuesta.getDisponiblePos());
        assertTrue(respuesta.getDisponibleTienda());
    }

    @Test
    @DisplayName("Editar sin indicar los canales los conserva; indicándolos, los cambia")
    void actualizarCanalesEnLaEdicion() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha").disponiblePos(false)
                .categoria(categoria).precio(new BigDecimal("0.25")).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));
        when(productoRepository.existsByCodigoAndIdNot(anyString(), eq(3))).thenReturn(false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria));

        service.actualizar(3, solicitud("PAN-03"), true);
        assertFalse(existente.getDisponiblePos());
        assertTrue(existente.getDisponibleTienda());

        ProductoRequest request = solicitud("PAN-03");
        request.setDisponiblePos(true);
        request.setDisponibleTienda(false);
        service.actualizar(3, request, true);
        assertTrue(existente.getDisponiblePos());
        assertFalse(existente.getDisponibleTienda());
    }

    @Test
    @DisplayName("El PATCH de canales cambia solo el canal indicado y registra el valor anterior y el posterior")
    void patchCanalesRegistraBitacora() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));

        ProductoResponse respuesta = service.actualizarCanales(3,
                CanalesProductoRequest.builder().disponibleTienda(false).build());

        assertTrue(respuesta.getDisponiblePos());
        assertFalse(respuesta.getDisponibleTienda());
        assertTrue(existente.getDisponiblePos());
        assertFalse(existente.getDisponibleTienda());
        verify(productoRepository).save(existente);
        verify(logService).registrarCambio(eq("ACTUALIZACION_INFORMACION"), eq("Se cambiaron los canales de venta del producto Concha"),
                eq(Map.of("disponiblePos", true, "disponibleTienda", true)),
                eq(Map.of("disponiblePos", true, "disponibleTienda", false)));
    }

    @Test
    @DisplayName("El PATCH de canales puede cambiar ambos canales a la vez")
    void patchAmbosCanales() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));

        service.actualizarCanales(3, CanalesProductoRequest.builder().disponiblePos(false).disponibleTienda(false).build());

        assertFalse(existente.getDisponiblePos());
        assertFalse(existente.getDisponibleTienda());
        verify(logService).registrarCambio(anyString(), anyString(),
                eq(Map.of("disponiblePos", true, "disponibleTienda", true)),
                eq(Map.of("disponiblePos", false, "disponibleTienda", false)));
    }

    @Test
    @DisplayName("El PATCH de canales sin cambios reales no ensucia la bitacora")
    void patchSinCambiosNoRegistra() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha")
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));

        service.actualizarCanales(3, CanalesProductoRequest.builder().disponiblePos(true).build());

        verify(logService, never()).registrarCambio(anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("El PATCH de canales exige al menos un canal")
    void patchSinCanalesEsInvalido() {
        assertThrows(SolicitudInvalidaException.class,
                () -> service.actualizarCanales(3, new CanalesProductoRequest()));
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("El PATCH de canales de un producto inexistente responde 404")
    void patchProductoInexistente() {
        when(productoRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> service.actualizarCanales(99, CanalesProductoRequest.builder().disponiblePos(false).build()));
    }

    @Test
    @DisplayName("Deshabilitar un canal no cambia si el producto esta activo")
    void patchNoTocaElEstadoActivo() throws Exception {
        Producto existente = Producto.builder().id(3).nombre("Concha").activo(true)
                .categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(3)).thenReturn(Optional.of(existente));

        service.actualizarCanales(3, CanalesProductoRequest.builder().disponiblePos(false).disponibleTienda(false).build());

        assertTrue(existente.getActivo());
    }

    @Test
    @DisplayName("El catalogo publico (tienda) no devuelve los productos con la tienda deshabilitada")
    void catalogoPublicoExcluyeTiendaDeshabilitada() {
        Producto visible = Producto.builder().id(1).nombre("Pan").categoria(categoria).precio(BigDecimal.ONE).build();
        Producto soloPos = Producto.builder().id(2).nombre("Concha").categoria(categoria).precio(BigDecimal.ONE)
                .disponibleTienda(false).build();
        when(productoRepository.findByActivoTrue()).thenReturn(List.of(visible, soloPos));

        assertEquals(List.of("Pan"), service.listarActivos().stream().map(ProductoResponse::getNombre).toList());
        assertEquals(List.of("Pan"), service.listarActivos(null).stream().map(ProductoResponse::getNombre).toList());
        assertEquals(List.of("Pan"),
                service.listarActivos(null, CanalVenta.TIENDA).stream().map(ProductoResponse::getNombre).toList());
        assertEquals(List.of("Pan"),
                service.listarActivos(null, null).stream().map(ProductoResponse::getNombre).toList());
    }

    @Test
    @DisplayName("El catalogo del punto de venta no devuelve los productos con el POS deshabilitado")
    void catalogoPosExcluyePosDeshabilitado() {
        Producto ambos = Producto.builder().id(1).nombre("Pan").categoria(categoria).precio(BigDecimal.ONE).build();
        Producto soloTienda = Producto.builder().id(2).nombre("Concha").categoria(categoria).precio(BigDecimal.ONE)
                .disponiblePos(false).build();
        Producto soloPos = Producto.builder().id(3).nombre("Cuernito").categoria(categoria).precio(BigDecimal.ONE)
                .disponibleTienda(false).build();
        when(productoRepository.findByActivoTrue()).thenReturn(List.of(ambos, soloTienda, soloPos));

        assertEquals(List.of("Pan", "Cuernito"),
                service.listarActivos(null, CanalVenta.POS).stream().map(ProductoResponse::getNombre).toList());
    }

    @Test
    @DisplayName("Desactivar el producto lo saca de ambos canales aunque esten habilitados")
    void inactivoNoApareceEnNingunCanal() {
        when(productoRepository.findByActivoTrue()).thenReturn(List.of());

        assertTrue(service.listarActivos(null, CanalVenta.POS).isEmpty());
        assertTrue(service.listarActivos(null, CanalVenta.TIENDA).isEmpty());
    }

    private ProductoRequest solicitud(String codigo) {
        return ProductoRequest.builder()
                .codigo(codigo)
                .nombre("Pan frances")
                .precio(new BigDecimal("0.25"))
                .categoriaId(1)
                .unidadVenta("unidad")
                .especialidad(Especialidad.PAN_FRANCES)
                .build();
    }
}
