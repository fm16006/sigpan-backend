package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.TotalCambioException;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Empresa;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Promocion;
import ues.edu.sv.panaderia.modelo.entity.PromocionProducto;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.EscalaPrecioRepository;
import ues.edu.sv.panaderia.repository.PromocionProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionRepository;
import ues.edu.sv.panaderia.config.RelojConfig;
import ues.edu.sv.panaderia.repository.PedidoEstadoRepository;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CorteCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    @Mock
    private VentaRepository ventaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private VentaDetalleRepository ventaDetalleRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private LogService logService;

    @Mock
    private MovimientoInventarioService movimientoInventarioService;

    @Mock
    private PedidoEstadoRepository pedidoEstadoRepository;

    @Mock
    private SucursalRepository sucursalRepository;

    @Mock
    private CajaRepository cajaRepository;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    @Mock
    private PromocionRepository promocionRepository;

    @Mock
    private PromocionProductoRepository promocionProductoRepository;

    @Mock
    private ues.edu.sv.panaderia.repository.PromocionCategoriaRepository promocionCategoriaRepository;

    @Mock
    private ComboRepository comboRepository;

    @Mock
    private ComboDetalleRepository comboDetalleRepository;

    @Mock
    private EscalaPrecioRepository escalaPrecioRepository;

    @Mock
    private ues.edu.sv.panaderia.repository.EmpresaRepository empresaRepository;

    private VentaService service;

    /** Existencia por defecto de cada producto de la prueba, igual en todas las sucursales. */
    private final Map<Integer, BigDecimal> existencias = new java.util.HashMap<>();

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();
    private final Sucursal norte = Sucursal.builder().id(2).nombre("Norte").codigo("NOR").build();
    private final Caja caja01 = Caja.builder().id(10).sucursal(principal).nombre("Caja 01").codigo("C01").build();
    private final Caja caja02 = Caja.builder().id(11).sucursal(principal).nombre("Caja 02").codigo("C02").build();
    private final Caja cajaNorte = Caja.builder().id(20).sucursal(norte).nombre("Caja 01").codigo("C01").build();

    private final Usuario cliente = Usuario.builder().id(7).nombre("Ana").sucursal(principal).build();

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-10-10T15:00:00Z"), RelojConfig.ZONA_ESTABLECIMIENTO);
        MotorPromocionesService motor = new MotorPromocionesService(productoRepository, promocionRepository,
                promocionProductoRepository, promocionCategoriaRepository, comboRepository, comboDetalleRepository,
                escalaPrecioRepository, reloj);

        service = new VentaService(ventaRepository, usuarioRepository, new VentaMapper(),
                ventaDetalleRepository, new VentaDetalleMapper(), productoRepository,
                logService, new ObjectMapper().findAndRegisterModules(),
                movimientoInventarioService, pedidoEstadoRepository, motor, sucursalRepository, cajaRepository,
                inventarioSucursalService, new CalculadoraIva(empresaRepository));

        lenient().when(inventarioSucursalService.existenciaProducto(anyInt(), anyInt()))
                .thenAnswer(i -> existencias.getOrDefault(i.<Integer>getArgument(0), new BigDecimal("100")));
        lenient().when(inventarioSucursalService.productoEn(any(), any())).thenAnswer(i -> {
            Producto producto = i.getArgument(0);
            return InventarioProducto.builder().id(producto.getId() * 10).producto(producto)
                    .sucursal(i.getArgument(1)).cantidad(existencias.get(producto.getId())).build();
        });

        lenient().when(sucursalRepository.findFirstByActivoTrueOrderByIdAsc()).thenReturn(Optional.of(principal));
        lenient().when(cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(1)).thenReturn(Optional.of(caja01));
        lenient().when(cajaRepository.findById(10)).thenReturn(Optional.of(caja01));
        lenient().when(cajaRepository.findById(11)).thenReturn(Optional.of(caja02));
        lenient().when(cajaRepository.findById(20)).thenReturn(Optional.of(cajaNorte));

        lenient().when(usuarioRepository.findById(7)).thenReturn(Optional.of(cliente));
        lenient().when(ventaRepository.save(any(Venta.class))).thenAnswer(invocacion -> {
            Venta venta = invocacion.getArgument(0);
            venta.setId(100);
            return venta;
        });
    }

    @Test
    @DisplayName("Anular un pedido registra ANULACION_VENTA con estado y total anteriores y posteriores")
    void anularRegistraBitacora() throws Exception {
        Venta venta = pedido("EN_PREPARACION");
        venta.setTotal(new BigDecimal("4.00"));
        when(ventaRepository.findById(50)).thenReturn(Optional.of(venta));
        when(ventaDetalleRepository.findByVentaId(50)).thenReturn(List.of());

        service.cambiarEstadoPedido(50, "CANCELADO");

        verify(logService).registrarCambio(eq("ANULACION_VENTA"), anyString(),
                eq(Map.of("estado", "EN_PREPARACION", "total", new BigDecimal("4.00"))),
                eq(Map.of("estado", "CANCELADO", "total", new BigDecimal("4.00"))));
    }

    @Test
    @DisplayName("la venta de mostrador usa la sucursal del cajero y su primera caja activa si no se indica caja")
    void mostradorUsaCajaPorDefecto() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));

        VentaResponse venta = service.registrarMostrador(lineas(1, 1), 7);

        assertEquals(1, venta.getSucursalId());
        assertEquals("Principal", venta.getSucursal());
        assertEquals(10, venta.getCajaId());
        assertEquals("Caja 01", venta.getCaja());
    }

    @Test
    @DisplayName("la venta de mostrador acepta una caja de la sucursal del cajero")
    void mostradorConCajaElegida() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        RegistroVentaRequest request = lineas(1, 1);
        request.setCajaId(11);

        VentaResponse venta = service.registrarMostrador(request, 7);

        assertEquals(11, venta.getCajaId());
        assertEquals("Caja 02", venta.getCaja());
    }

    @Test
    @DisplayName("la venta de mostrador rechaza una caja de otra sucursal")
    void mostradorRechazaCajaAjena() {
        RegistroVentaRequest request = lineas(1, 1);
        request.setCajaId(20);

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarMostrador(request, 7));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("la venta de mostrador rechaza una caja desactivada")
    void mostradorRechazaCajaInactiva() {
        caja02.setActivo(false);
        RegistroVentaRequest request = lineas(1, 1);
        request.setCajaId(11);

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarMostrador(request, 7));
    }

    @Test
    @DisplayName("el personal sin sucursal no puede vender en mostrador")
    void mostradorSinSucursal() {
        Usuario sinSucursal = Usuario.builder().id(8).nombre("Luis").build();
        when(usuarioRepository.findById(8)).thenReturn(Optional.of(sinSucursal));

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarMostrador(lineas(1, 1), 8));
    }

    @Test
    @DisplayName("el pedido en linea se asigna a la sucursal activa mas antigua y no usa caja")
    void pedidoEnLineaSinCaja() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        Usuario clienteWeb = Usuario.builder().id(9).nombre("Clienta").build();
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(clienteWeb));

        VentaResponse venta = service.registrarPedido(lineas(1, 1), 9);

        assertEquals(1, venta.getSucursalId());
        assertEquals(null, venta.getCajaId());
    }

    @Test
    @DisplayName("el corte del cajero no puede pedir otra sucursal")
    void corteCajeroOtraSucursal() {
        assertThrows(AccesoDenegadoException.class,
                () -> service.corte(LocalDate.of(2026, 10, 10), 7, false, 2, null));
    }

    @Test
    @DisplayName("el corte del administrador rechaza una caja que no es de la sucursal pedida")
    void corteCajaDeOtraSucursal() {
        assertThrows(SolicitudInvalidaException.class,
                () -> service.corte(LocalDate.of(2026, 10, 10), 1, true, 2, 10));
    }

    @Test
    @DisplayName("el corte del administrador filtra por sucursal y caja sin limitarse a un usuario")
    void corteAdministradorConFiltros() {
        when(ventaRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of());

        CorteCajaResponse corte = service.corte(LocalDate.of(2026, 10, 10), 1, true, 1, 10);

        assertEquals(0, corte.getCantidadVentas());
        verify(usuarioRepository, never()).findById(1);
        verify(ventaRepository).findAll(any(Specification.class), any(Sort.class));
    }

    @Test
    @DisplayName("listar ventas por sucursal valida la caja contra la sucursal")
    void listarPorSucursalYCaja() {
        when(ventaRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of());

        assertEquals(0, service.listar(1, 10).size());
        assertThrows(SolicitudInvalidaException.class, () -> service.listar(2, 10));
    }

    @Test
    @DisplayName("la venta de mostrador rechaza un producto deshabilitado en el punto de venta y nombra el producto")
    void mostradorRechazaProductoSinPos() {
        Producto sinPos = producto(1, "1.00", true);
        sinPos.setDisponiblePos(false);
        when(productoRepository.findById(1)).thenReturn(Optional.of(sinPos));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrarMostrador(lineas(1, 1), 7));

        assertEquals("El producto 'Producto 1' no está habilitado en el punto de venta.", error.getMessage());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("el pedido en linea rechaza un producto deshabilitado en la tienda y nombra el producto")
    void pedidoRechazaProductoSinTienda() {
        Producto sinTienda = producto(1, "1.00", true);
        sinTienda.setDisponibleTienda(false);
        when(productoRepository.findById(1)).thenReturn(Optional.of(sinTienda));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrarPedido(lineas(1, 1), 7));

        assertEquals("El producto 'Producto 1' no está habilitado en la tienda en línea.", error.getMessage());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("cada canal respeta solo su interruptor: sin POS se puede pedir en linea y sin tienda se puede vender en mostrador")
    void canalesSonIndependientes() throws Exception {
        Producto soloTienda = producto(1, "1.00", true);
        soloTienda.setDisponiblePos(false);
        Producto soloPos = producto(2, "1.00", true);
        soloPos.setDisponibleTienda(false);
        when(productoRepository.findById(1)).thenReturn(Optional.of(soloTienda));
        when(productoRepository.findById(2)).thenReturn(Optional.of(soloPos));

        assertEquals(VentaService.TIPO_EN_LINEA, service.registrarPedido(lineas(1, 1), 7).getTipo());
        assertEquals(VentaService.TIPO_MOSTRADOR, service.registrarMostrador(lineas(2, 1), 7).getTipo());
    }

    private Producto producto(int id, String precio, boolean activo) {
        return producto(id, precio, activo, "100");
    }

    private Producto producto(int id, String precio, boolean activo, String existencia) {
        Producto producto = Producto.builder().id(id).nombre("Producto " + id)
                .precio(new BigDecimal(precio)).activo(activo).build();
        // Por defecto el producto tiene la misma existencia en cualquier sucursal; las pruebas por sucursal la afinan.
        existencias.put(id, new BigDecimal(existencia));
        return producto;
    }

    private Venta pedido(String estado) {
        return Venta.builder().id(50).usuario(cliente).sucursal(principal)
                .tipo(VentaService.TIPO_EN_LINEA).estado(estado).build();
    }

    private RegistroVentaRequest lineas(int... productoYCantidad) {
        List<LineaVentaRequest> lista = new ArrayList<>();
        for (int i = 0; i < productoYCantidad.length; i += 2) {
            lista.add(new LineaVentaRequest(productoYCantidad[i], productoYCantidad[i + 1]));
        }
        return new RegistroVentaRequest(lista);
    }

    @Test
    @DisplayName("el pedido suma las lineas con el precio vigente del producto")
    void pedidoCalculaTotal() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "0.25", true)));
        when(productoRepository.findById(2)).thenReturn(Optional.of(producto(2, "12.50", true)));

        VentaResponse venta = service.registrarPedido(lineas(1, 4, 2, 1), 7);

        assertEquals(0, new BigDecimal("13.50").compareTo(venta.getTotal()));
        assertEquals(VentaService.TIPO_EN_LINEA, venta.getTipo());
        assertEquals("PENDIENTE", venta.getEstado());
        assertEquals(7, venta.getUsuarioId());
        assertEquals(2, venta.getDetalles().size());
        assertEquals(0, new BigDecimal("1.00").compareTo(venta.getDetalles().get(0).getSubtotal()));
    }

    @Test
    @DisplayName("la venta de mostrador queda completada y a nombre del cajero")
    void mostradorQuedaCompletada() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));

        VentaResponse venta = service.registrarMostrador(lineas(1, 3), 7);

        assertEquals(VentaService.TIPO_MOSTRADOR, venta.getTipo());
        assertEquals("COMPLETADA", venta.getEstado());
        assertEquals(0, new BigDecimal("6.00").compareTo(venta.getTotal()));
    }

    @Test
    @DisplayName("no se puede vender un producto inactivo")
    void rechazaProductoInactivo() {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.00", false)));

        assertThrows(SolicitudInvalidaException.class,
                () -> service.registrarPedido(lineas(1, 1), 7));
    }

    @Test
    @DisplayName("no se vende mas de lo que hay en existencia")
    void rechazaSinExistencia() {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.00", true, "3")));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrarMostrador(lineas(1, 2, 1, 2), 7));

        assertTrue(error.getMessage().contains("disponible 3, solicitado 4"), error.getMessage());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("la venta descuenta la existencia con una salida por producto")
    void ventaDescuentaInventario() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.00", true, "10")));

        service.registrarMostrador(lineas(1, 2, 1, 3), 7);

        ArgumentCaptor<MovimientoProductoRequest> salida = ArgumentCaptor.forClass(MovimientoProductoRequest.class);
        verify(movimientoInventarioService, times(1)).crear(salida.capture());
        assertEquals("SALIDA", salida.getValue().getTipo());
        assertEquals(0, new BigDecimal("5").compareTo(salida.getValue().getCantidad()));
    }

    @Test
    @DisplayName("cada linea guarda el costo unitario vigente al venderse, copiado como valor (DD-09)")
    void lineaGuardaElCostoDelMomento() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.00", true, "10")));
        when(movimientoInventarioService.costoVigenteProducto(10)).thenReturn(new BigDecimal("0.4250"));

        service.registrarMostrador(lineas(1, 2), 7);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<VentaDetalle>> detalles = ArgumentCaptor.forClass(List.class);
        verify(ventaDetalleRepository).saveAll(detalles.capture());
        assertEquals(1, detalles.getValue().size());
        assertEquals(0, new BigDecimal("0.4250").compareTo(detalles.getValue().get(0).getCostoUnitario()));
    }

    @Test
    @DisplayName("la disponibilidad del mostrador es la de la sucursal del cajero, no la de otra")
    void mostradorUsaLaExistenciaDeSuSucursal() {
        Usuario cajeroNorte = Usuario.builder().id(30).nombre("Cajero Norte").sucursal(norte).build();
        when(usuarioRepository.findById(30)).thenReturn(Optional.of(cajeroNorte));
        when(cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(2)).thenReturn(Optional.of(cajaNorte));
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.00", true, "100")));
        // Principal tiene 100 pero Norte no tiene ninguno
        when(inventarioSucursalService.existenciaProducto(1, 2)).thenReturn(BigDecimal.ZERO);

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrarMostrador(lineas(1, 1), 30));

        assertTrue(error.getMessage().contains("disponible 0, solicitado 1"), error.getMessage());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("la venta de mostrador descuenta del inventario de la sucursal del cajero")
    void mostradorDescuentaDeSuSucursal() throws Exception {
        Usuario cajeroNorte = Usuario.builder().id(30).nombre("Cajero Norte").sucursal(norte).build();
        when(usuarioRepository.findById(30)).thenReturn(Optional.of(cajeroNorte));
        when(cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(2)).thenReturn(Optional.of(cajaNorte));
        Producto pan = producto(1, "1.00", true, "10");
        when(productoRepository.findById(1)).thenReturn(Optional.of(pan));

        service.registrarMostrador(lineas(1, 2), 30);

        verify(inventarioSucursalService).productoEn(pan, norte);
    }

    @Test
    @DisplayName("el pedido en linea valida y descuenta la existencia de la sucursal que atiende la tienda en linea")
    void pedidoEnLineaUsaLaSucursalEnLinea() throws Exception {
        Producto pan = producto(1, "1.00", true, "10");
        when(productoRepository.findById(1)).thenReturn(Optional.of(pan));
        Usuario clienteWeb = Usuario.builder().id(9).nombre("Clienta").build();
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(clienteWeb));
        // Norte tiene mucho, pero la tienda en linea es Principal, que esta agotada
        when(inventarioSucursalService.existenciaProducto(1, 1)).thenReturn(BigDecimal.ZERO);
        lenient().when(inventarioSucursalService.existenciaProducto(1, 2)).thenReturn(new BigDecimal("50"));

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarPedido(lineas(1, 1), 9));

        when(inventarioSucursalService.existenciaProducto(1, 1)).thenReturn(new BigDecimal("5"));
        service.registrarPedido(lineas(1, 1), 9);
        verify(inventarioSucursalService).productoEn(pan, principal);
    }

    @Test
    @DisplayName("cancelar un pedido devuelve el producto a la sucursal que lo despacho")
    void cancelarDevuelveASuSucursal() throws Exception {
        Venta venta = pedido("EN_PREPARACION");
        venta.setSucursal(norte);
        Producto pan = producto(1, "1.00", true);
        when(ventaRepository.findById(50)).thenReturn(Optional.of(venta));
        when(ventaDetalleRepository.findByVentaId(50)).thenReturn(List.of(
                VentaDetalle.builder().id(1).venta(venta).producto(pan)
                        .cantidad(4).precio(BigDecimal.ONE).subtotal(new BigDecimal("4.00")).build()));
        when(movimientoInventarioService.costoVigenteProducto(10)).thenReturn(new BigDecimal("0.40"));

        service.cambiarEstadoPedido(50, "CANCELADO");

        verify(inventarioSucursalService).productoEn(pan, norte);
    }

    @Test
    @DisplayName("un pedido no salta estados ni vuelve atras")
    void transicionInvalida() {
        when(ventaRepository.findById(50)).thenReturn(Optional.of(pedido("ENTREGADO")));

        assertThrows(ConflictoException.class, () -> service.cambiarEstadoPedido(50, "PENDIENTE"));
    }

    @Test
    @DisplayName("una venta de mostrador no cambia de estado como pedido")
    void mostradorNoCambiaEstado() {
        Venta venta = pedido("COMPLETADA");
        venta.setTipo(VentaService.TIPO_MOSTRADOR);
        when(ventaRepository.findById(50)).thenReturn(Optional.of(venta));

        assertThrows(ConflictoException.class, () -> service.cambiarEstadoPedido(50, "CANCELADO"));
    }

    @Test
    @DisplayName("cancelar un pedido devuelve el producto al inventario y queda en el historial")
    void cancelarDevuelveInventario() throws Exception {
        Venta venta = pedido("EN_PREPARACION");
        when(ventaRepository.findById(50)).thenReturn(Optional.of(venta));
        when(ventaDetalleRepository.findByVentaId(50)).thenReturn(List.of(
                VentaDetalle.builder().id(1).venta(venta).producto(producto(1, "1.00", true))
                        .cantidad(4).precio(BigDecimal.ONE).subtotal(new BigDecimal("4.00")).build()));
        when(movimientoInventarioService.costoVigenteProducto(10)).thenReturn(new BigDecimal("0.40"));

        service.cambiarEstadoPedido(50, "CANCELADO");

        ArgumentCaptor<MovimientoProductoRequest> entrada = ArgumentCaptor.forClass(MovimientoProductoRequest.class);
        verify(movimientoInventarioService).crear(entrada.capture());
        assertEquals("ENTRADA", entrada.getValue().getTipo());
        assertEquals(0, new BigDecimal("0.40").compareTo(entrada.getValue().getCostoInicial()));
        assertEquals("CANCELADO", venta.getEstado());
        verify(pedidoEstadoRepository).save(any());
    }

    @Test
    @DisplayName("el corte no cuenta ventas canceladas")
    void corteSinCanceladas() {
        Venta valida = Venta.builder().id(1).usuario(cliente).tipo(VentaService.TIPO_MOSTRADOR)
                .estado("COMPLETADA").total(new BigDecimal("5.00")).build();
        Venta cancelada = Venta.builder().id(2).usuario(cliente).tipo(VentaService.TIPO_MOSTRADOR)
                .estado("CANCELADO").total(new BigDecimal("9.00")).build();
        when(ventaRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(valida, cancelada));

        CorteCajaResponse corte = service.corte(LocalDate.of(2026, 10, 10), 7, false, null, null);

        assertEquals(1, corte.getCantidadVentas());
        assertEquals(0, new BigDecimal("5.00").compareTo(corte.getTotal()));
    }

    @Test
    @DisplayName("el estado del pedido solo acepta valores conocidos")
    void rechazaEstadoDesconocido() {
        assertThrows(SolicitudInvalidaException.class,
                () -> service.cambiarEstadoPedido(1, "VOLANDO"));
    }

    @Test
    @DisplayName("el corte suma ventas y productos del cajero en la fecha")
    void corteSumaVentas() {
        Venta primera = Venta.builder().id(1).usuario(cliente).tipo(VentaService.TIPO_MOSTRADOR)
                .total(new BigDecimal("5.00")).build();
        Venta segunda = Venta.builder().id(2).usuario(cliente).tipo(VentaService.TIPO_MOSTRADOR)
                .total(new BigDecimal("2.50")).build();

        when(ventaRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(primera, segunda));
        when(ventaDetalleRepository.findByVentaId(anyInt())).thenAnswer(invocacion -> List.of(
                VentaDetalle.builder().id(1).venta(primera).producto(producto(1, "1.00", true))
                        .cantidad(2).precio(BigDecimal.ONE).subtotal(new BigDecimal("2.00")).build()));

        CorteCajaResponse corte = service.corte(LocalDate.of(2026, 10, 10), 7, false, null, null);

        assertEquals(2, corte.getCantidadVentas());
        assertEquals(4, corte.getProductosVendidos());
        assertEquals(0, new BigDecimal("7.50").compareTo(corte.getTotal()));
    }

    @Test
    @DisplayName("la venta guarda descuento y regla por linea, y el total es subtotal menos descuento")
    void ventaGuardaDescuentoYRegla() throws Exception {
        Promocion promo = Promocion.builder().id(5).tipo("PORCENTAJE").valor(new BigDecimal("10"))
                .fechaInicio(LocalDate.of(2026, 10, 1)).fechaFin(LocalDate.of(2026, 10, 31)).prioridad(0).build();
        Producto pan = producto(1, "2.00", true);
        when(productoRepository.findById(1)).thenReturn(Optional.of(pan));
        when(promocionRepository.findByActivoTrue()).thenReturn(List.of(promo));
        when(promocionProductoRepository.findByPromocionActivoTrue()).thenReturn(List.of(
                PromocionProducto.builder().id(1).promocion(promo).producto(pan).build()));

        VentaResponse venta = service.registrarMostrador(lineas(1, 3), 7);

        verify(ventaDetalleRepository).saveAll(any());
        VentaDetalleResponse linea = venta.getDetalles().get(0);
        assertEquals(0, new BigDecimal("0.60").compareTo(linea.getDescuento()));
        assertEquals("PROMOCION:5", linea.getReglaAplicada());
        assertEquals(0, new BigDecimal("6.00").compareTo(linea.getSubtotal()));

        assertEquals(0, new BigDecimal("6.00").compareTo(venta.getSubtotal()));
        assertEquals(0, new BigDecimal("0.60").compareTo(venta.getDescuento()));
        assertEquals(0, new BigDecimal("5.40").compareTo(venta.getTotal()));
        assertEquals(0, venta.getTotal().compareTo(venta.getSubtotal().subtract(venta.getDescuento())));
    }

    @Test
    @DisplayName("cotizar no registra ninguna venta")
    void cotizarNoGuarda() {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));

        var cotizacion = service.cotizar(lineas(1, 2));

        assertEquals(0, new BigDecimal("4.00").compareTo(cotizacion.getTotal()));
        verify(ventaRepository, never()).save(any());
        verify(ventaDetalleRepository, never()).saveAll(any());
    }

    // ------------------------------------------------------------------
    // HU-36: IVA configurable
    // ------------------------------------------------------------------

    private Empresa empresaConIva(boolean aplica, boolean incluido, String tasa) {
        Empresa empresa = Empresa.builder().id(1).aplicaIva(aplica).ivaIncluido(incluido)
                .tasaIva(new BigDecimal(tasa)).build();
        lenient().when(empresaRepository.findById(1)).thenReturn(Optional.of(empresa));
        return empresa;
    }

    private static void assertMonto(String esperado, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperado).compareTo(real), "esperado " + esperado + " pero fue " + real);
    }

    @Test
    @DisplayName("regla de oro: con la configuracion por defecto el total es el de siempre (suma de precios menos descuentos)")
    void reglaDeOroConfiguracionPorDefecto() throws Exception {
        empresaConIva(true, true, "13.00");
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "0.25", true)));
        when(productoRepository.findById(2)).thenReturn(Optional.of(producto(2, "12.50", true)));

        var cotizacion = service.cotizar(lineas(1, 4, 2, 1));
        VentaResponse mostrador = service.registrarMostrador(lineas(1, 4, 2, 1), 7);
        VentaResponse pedido = service.registrarPedido(lineas(1, 4, 2, 1), 7);

        // 4 x 0.25 + 12.50 = 13.50, igual que antes de existir la configuracion
        assertMonto("13.50", cotizacion.getTotal());
        assertMonto("13.50", mostrador.getTotal());
        assertMonto("13.50", pedido.getTotal());
        // el IVA va dentro del precio: 13.50 / 1.13 = 11.95 gravado
        assertMonto("11.95", mostrador.getVentasGravadas());
        assertMonto("1.55", mostrador.getIva());
        assertMonto("0.00", mostrador.getVentasExentas());
        assertTrue(mostrador.getIvaIncluido());
        assertMonto("13.00", mostrador.getTasaIvaAplicada());
    }

    @Test
    @DisplayName("sin datos de empresa se asume el IVA de siempre: 13 % incluido")
    void sinEmpresaSeAsumeLoDeSiempre() {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.13", true)));

        var cotizacion = service.cotizar(lineas(1, 1));

        assertMonto("1.13", cotizacion.getTotal());
        assertMonto("1.00", cotizacion.getVentasGravadas());
        assertMonto("0.13", cotizacion.getIva());
    }

    @Test
    @DisplayName("la cotizacion con IVA no incluido trae gravadas, exentas, iva y total a pagar")
    void cotizacionIvaNoIncluido() {
        empresaConIva(true, false, "13.00");
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.13", true)));
        Producto exento = producto(2, "1.00", true);
        exento.setExentoIva(true);
        when(productoRepository.findById(2)).thenReturn(Optional.of(exento));

        var cotizacion = service.cotizar(lineas(1, 2, 2, 1));

        assertMonto("2.26", cotizacion.getVentasGravadas());
        assertMonto("1.00", cotizacion.getVentasExentas());
        assertMonto("0.29", cotizacion.getIva());
        assertMonto("3.55", cotizacion.getTotal());
        assertMonto("3.26", cotizacion.getSubtotal());
        assertEquals(false, cotizacion.getIvaIncluido());
        assertEquals(true, cotizacion.getLineas().get(1).getExento());
    }

    @Test
    @DisplayName("la venta de mostrador con IVA no incluido guarda el desglose y el total a pagar con IVA")
    void mostradorIvaNoIncluido() throws Exception {
        empresaConIva(true, false, "13.00");
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.13", true)));
        Producto exento = producto(2, "1.00", true);
        exento.setExentoIva(true);
        when(productoRepository.findById(2)).thenReturn(Optional.of(exento));

        RegistroVentaRequest request = lineas(1, 2, 2, 1);
        request.setTotalEsperado(new BigDecimal("3.55"));
        VentaResponse venta = service.registrarMostrador(request, 7);

        assertMonto("3.55", venta.getTotal());
        assertMonto("2.26", venta.getVentasGravadas());
        assertMonto("1.00", venta.getVentasExentas());
        assertMonto("0.29", venta.getIva());
        assertMonto("13.00", venta.getTasaIvaAplicada());
        assertEquals(false, venta.getIvaIncluido());
        assertEquals(true, venta.getDetalles().get(1).getExento());
        assertEquals(false, venta.getDetalles().get(0).getExento());
    }

    @Test
    @DisplayName("el cobro exige el total con IVA: si el cliente cotizo antes de que el IVA dejara de ir incluido, se rechaza")
    void cobroConTotalViejoSeRechaza() throws Exception {
        empresaConIva(true, false, "13.00");
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.13", true)));

        RegistroVentaRequest request = lineas(1, 2);
        request.setTotalEsperado(new BigDecimal("2.26")); // total cotizado cuando el IVA iba incluido

        TotalCambioException error = assertThrows(TotalCambioException.class,
                () -> service.registrarMostrador(request, 7));

        assertTrue(error.getMessage().contains("$2.26") && error.getMessage().contains("$2.55"), error.getMessage());
        verify(ventaRepository, never()).save(any());
        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("la confirmacion del pedido en linea tambien recalcula y rechaza un total desactualizado")
    void pedidoConTotalViejoSeRechaza() throws Exception {
        empresaConIva(true, false, "13.00");
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.13", true)));

        RegistroVentaRequest viejo = lineas(1, 2);
        viejo.setTotalEsperado(new BigDecimal("2.26"));
        assertThrows(TotalCambioException.class, () -> service.registrarPedido(viejo, 7));

        RegistroVentaRequest vigente = lineas(1, 2);
        vigente.setTotalEsperado(new BigDecimal("2.55"));
        VentaResponse pedido = service.registrarPedido(vigente, 7);

        assertMonto("2.55", pedido.getTotal());
        assertMonto("2.26", pedido.getVentasGravadas());
        assertMonto("0.29", pedido.getIva());
        assertEquals(VentaService.TIPO_EN_LINEA, pedido.getTipo());
    }

    @Test
    @DisplayName("si la empresa no aplica IVA, la venta es toda exenta y sin IVA")
    void ventaSinIva() throws Exception {
        empresaConIva(false, true, "13.00");
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.13", true)));

        VentaResponse venta = service.registrarMostrador(lineas(1, 2), 7);

        assertMonto("2.26", venta.getTotal());
        assertMonto("0.00", venta.getVentasGravadas());
        assertMonto("2.26", venta.getVentasExentas());
        assertMonto("0.00", venta.getIva());
        assertEquals(false, venta.getAplicaIva());
    }

    @Test
    @DisplayName("cambiar la configuracion o marcar un producto exento no modifica las ventas ya registradas")
    void cambiarConfiguracionNoTocaVentasAnteriores() throws Exception {
        Empresa empresa = empresaConIva(true, true, "13.00");
        Producto pan = producto(1, "1.13", true);
        when(productoRepository.findById(1)).thenReturn(Optional.of(pan));

        VentaResponse original = service.registrarMostrador(lineas(1, 2), 7);
        assertMonto("2.26", original.getTotal());

        ArgumentCaptor<Venta> ventaCaptor = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(ventaCaptor.capture());
        Venta guardada = ventaCaptor.getValue();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<VentaDetalle>> detallesCaptor = ArgumentCaptor.forClass(List.class);
        verify(ventaDetalleRepository).saveAll(detallesCaptor.capture());

        // La empresa cambia todo: tasa 16 %, IVA no incluido y luego deja de aplicarlo; el producto pasa a exento.
        empresa.setTasaIva(new BigDecimal("16.00"));
        empresa.setIvaIncluido(false);
        empresa.setAplicaIva(false);
        pan.setExentoIva(true);

        when(ventaRepository.findByUsuarioIdOrderByFechaDesc(7)).thenReturn(List.of(guardada));
        when(ventaDetalleRepository.findByVentaId(100)).thenReturn(detallesCaptor.getValue());
        VentaResponse reimpresa = service.misPedidos(7).get(0);

        assertMonto("2.26", reimpresa.getTotal());
        assertMonto("2.00", reimpresa.getVentasGravadas());
        assertMonto("0.00", reimpresa.getVentasExentas());
        assertMonto("0.26", reimpresa.getIva());
        assertMonto("13.00", reimpresa.getTasaIvaAplicada());
        assertEquals(true, reimpresa.getAplicaIva());
        assertEquals(true, reimpresa.getIvaIncluido());
        assertEquals(false, reimpresa.getDetalles().get(0).getExento());
        assertMonto("1.0000", reimpresa.getDetalles().get(0).getPrecioUnitarioSinIva());

        // Una venta nueva ya usa la configuracion nueva (no aplica IVA y el producto es exento).
        VentaResponse nueva = service.registrarMostrador(lineas(1, 2), 7);
        assertMonto("2.26", nueva.getVentasExentas());
        assertMonto("0.00", nueva.getIva());
        assertEquals(false, nueva.getAplicaIva());
    }
}
