package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.TotalCambioException;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Empresa;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.repository.TurnoCajaRepository;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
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
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LineaCotizadaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.modelo.mapper.PedidoEstadoMapper;
import ues.edu.sv.panaderia.modelo.entity.PedidoEstado;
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
import static org.junit.jupiter.api.Assertions.assertNull;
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
    private TurnoCajaRepository turnoCajaRepository;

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

    @Mock
    private NotificadorPedidos notificador;

    @Mock
    private ues.edu.sv.panaderia.repository.LiquidacionRepository liquidacionRepository;

    private VentaService service;

    /** Existencia por defecto de cada producto de la prueba. */
    private final Map<Integer, BigDecimal> existencias = new java.util.HashMap<>();

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();
    private final Caja caja01 = Caja.builder().id(10).sucursal(principal).nombre("Caja 01").codigo("C01").build();

    private final Usuario cliente = Usuario.builder().id(7).nombre("Ana").sucursal(principal).build();

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-10-10T15:00:00Z"), RelojConfig.ZONA_ESTABLECIMIENTO);
        MotorPromocionesService motor = new MotorPromocionesService(productoRepository, promocionRepository,
                promocionProductoRepository, promocionCategoriaRepository, comboRepository, comboDetalleRepository,
                escalaPrecioRepository, liquidacionRepository, inventarioSucursalService, reloj);

        service = new VentaService(ventaRepository, usuarioRepository, new VentaMapper(),
                ventaDetalleRepository, new VentaDetalleMapper(), productoRepository,
                logService, new ObjectMapper().findAndRegisterModules(),
                movimientoInventarioService, pedidoEstadoRepository, motor, turnoCajaRepository,
                inventarioSucursalService, new CalculadoraIva(empresaRepository), notificador,
                new PedidoEstadoMapper(), reloj);

        lenient().when(inventarioSucursalService.existenciaProducto(anyInt()))
                .thenAnswer(i -> existencias.getOrDefault(i.<Integer>getArgument(0), new BigDecimal("100")));
        lenient().when(inventarioSucursalService.productoEn(any())).thenAnswer(i -> {
            Producto producto = i.getArgument(0);
            return InventarioProducto.builder().id(producto.getId() * 10).producto(producto)
                    .sucursal(principal).cantidad(existencias.get(producto.getId())).build();
        });

        // El motor carga la canasta en lote (HU-32); se responde con los mismos productos que cada prueba fija por id.
        lenient().when(productoRepository.findAllById(any())).thenAnswer(i -> {
            List<Producto> encontrados = new ArrayList<>();
            i.<Iterable<Integer>>getArgument(0).forEach(id -> productoRepository.findById(id).ifPresent(encontrados::add));
            return encontrados;
        });
        lenient().when(inventarioSucursalService.principal()).thenReturn(principal);
        lenient().when(turnoCajaRepository.findFirstByUsuarioIdAndEstado(anyInt(), eq(TurnoCaja.ABIERTO)))
                .thenAnswer(i -> Optional.of(TurnoCaja.builder().id(5).caja(caja01)
                        .usuario(Usuario.builder().id(i.getArgument(0)).build()).build()));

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
        when(ventaRepository.buscarParaActualizar(50)).thenReturn(Optional.of(venta));
        when(ventaDetalleRepository.findByVentaId(50)).thenReturn(List.of());

        service.cambiarEstadoPedido(50, "CANCELADO");

        verify(logService).registrarCambio(eq("ANULACION_VENTA"), anyString(),
                eq(Map.of("estado", "EN_PREPARACION", "total", new BigDecimal("4.00"))),
                eq(Map.of("estado", "CANCELADO", "total", new BigDecimal("4.00"))));
    }

    @Test
    @DisplayName("HU-38: la venta de mostrador va a la caja y al turno abierto del cajero")
    void mostradorUsaCajaDelTurno() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));

        VentaResponse venta = service.registrarMostrador(lineas(1, 1), 7);

        assertEquals(10, venta.getCajaId());
        assertEquals("Caja 01", venta.getCaja());
        ArgumentCaptor<Venta> guardada = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(guardada.capture());
        assertEquals(5, guardada.getValue().getTurno().getId());
    }

    @Test
    @DisplayName("HU-38: rechaza una caja distinta a la del turno abierto")
    void mostradorRechazaOtraCaja() {
        RegistroVentaRequest request = lineas(1, 1);
        request.setCajaId(11);

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarMostrador(request, 7));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("HU-38: sin turno abierto no se vende en mostrador")
    void mostradorSinTurno() {
        when(turnoCajaRepository.findFirstByUsuarioIdAndEstado(7, TurnoCaja.ABIERTO)).thenReturn(Optional.empty());

        assertThrows(ConflictoException.class, () -> service.registrarMostrador(lineas(1, 1), 7));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("el personal sin sucursal asignada vende en la sucursal principal")
    void mostradorSinSucursal() throws Exception {
        Usuario sinSucursal = Usuario.builder().id(8).nombre("Luis").build();
        when(usuarioRepository.findById(8)).thenReturn(Optional.of(sinSucursal));
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));

        VentaResponse venta = service.registrarMostrador(lineas(1, 1), 8);

        assertEquals(10, venta.getCajaId());
        ArgumentCaptor<Venta> guardada = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(guardada.capture());
        assertEquals(principal, guardada.getValue().getSucursal());
    }

    @Test
    @DisplayName("el pedido en linea queda en la sucursal principal y no usa caja")
    void pedidoEnLineaSinCaja() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        Usuario clienteWeb = Usuario.builder().id(9).nombre("Clienta").build();
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(clienteWeb));

        VentaResponse venta = service.registrarPedido(lineas(1, 1), 9);

        assertEquals(null, venta.getCajaId());
    }

    @Test
    @DisplayName("Un total negativo nunca se persiste: se rechaza antes de guardar la venta o mover el inventario")
    void totalNegativoNoSePersiste() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "0.50", true)));
        MotorPromocionesService motorDefectuoso = org.mockito.Mockito.mock(MotorPromocionesService.class);
        when(motorDefectuoso.cotizar(any())).thenReturn(CotizacionResponse.builder()
                .lineas(List.of(LineaCotizadaResponse.builder().productoId(1).cantidad(1)
                        .precioUnitario(new BigDecimal("0.50")).subtotal(new BigDecimal("-0.50"))
                        .descuento(BigDecimal.ZERO).total(new BigDecimal("-0.50")).exento(false).build()))
                .subtotal(new BigDecimal("-0.50")).descuento(BigDecimal.ZERO).total(new BigDecimal("-0.50")).build());
        org.springframework.test.util.ReflectionTestUtils.setField(service, "motorPromociones", motorDefectuoso);

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarPedido(lineas(1, 1), 7));

        verify(ventaRepository, never()).save(any());
        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("C-7: mensajes de la API sin voseo y con tildes (estado, turno, retiro)")
    void mensajesSinVoseo() {
        when(turnoCajaRepository.findFirstByUsuarioIdAndEstado(7, TurnoCaja.ABIERTO)).thenReturn(Optional.empty());
        assertEquals("Abre un turno de caja antes de vender.", assertThrows(ConflictoException.class,
                () -> service.registrarMostrador(lineas(1, 1), 7)).getMessage());

        assertEquals("Estado no válido: LISTISIMO", assertThrows(SolicitudInvalidaException.class,
                () -> service.cambiarEstadoPedido(50, "LISTISIMO", 7)).getMessage());

        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        RegistroVentaRequest pedido = lineas(1, 1);
        pedido.setModalidad("VOLANDO");
        assertEquals("Elige retiro en tienda o entrega a domicilio.", assertThrows(SolicitudInvalidaException.class,
                () -> service.registrarPedido(pedido, 7)).getMessage());
    }

    @Test
    @DisplayName("el corte del administrador no se limita a un usuario")
    void corteAdministradorConFiltros() {
        when(ventaRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of());

        CorteCajaResponse corte = service.corte(LocalDate.of(2026, 10, 10), 1, true);

        assertEquals(0, corte.getCantidadVentas());
        verify(usuarioRepository, never()).findById(1);
        verify(ventaRepository).findAll(any(Specification.class), any(Sort.class));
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

        // HU-40: el error trae lo disponible para proponer el ajuste.
        var faltante = ((ues.edu.sv.panaderia.excepcion.ExistenciaInsuficienteException) error).getFaltantes().get(0);
        assertEquals(1, faltante.productoId());
        assertEquals(4, faltante.solicitado());
        assertEquals(3, faltante.disponible());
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
    @DisplayName("HU-36: la linea se inserta con tipo de item y unidad del DTE, y la venta con su total en letras")
    void lineaYVentaLlevanCamposDte() throws Exception {
        Producto pan = producto(1, "12.50", true, "10");
        Producto docena = producto(2, "3.00", true, "10");
        docena.setUnidadVenta("docena");
        when(productoRepository.findById(1)).thenReturn(Optional.of(pan));
        when(productoRepository.findById(2)).thenReturn(Optional.of(docena));

        VentaResponse respuesta = service.registrarMostrador(lineas(1, 1, 2, 1), 7);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<VentaDetalle>> detalles = ArgumentCaptor.forClass(List.class);
        verify(ventaDetalleRepository).saveAll(detalles.capture());
        Map<Integer, VentaDetalle> porProducto = detalles.getValue().stream()
                .collect(java.util.stream.Collectors.toMap(d -> d.getProducto().getId(), d -> d));
        assertEquals(1, porProducto.get(1).getTipoItem());
        assertEquals(59, porProducto.get(1).getUniMedida());
        assertEquals(58, porProducto.get(2).getUniMedida());

        // Se fija antes del INSERT de la venta, no con un UPDATE posterior.
        ArgumentCaptor<Venta> guardada = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(guardada.capture());
        assertEquals("QUINCE 50/100 DÓLARES", guardada.getValue().getTotalLetras());
        assertEquals("QUINCE 50/100 DÓLARES", respuesta.getTotalLetras());
        assertNull(respuesta.getSelloRecepcion());
        assertEquals(59, respuesta.getDetalles().stream()
                .filter(d -> d.getProductoId() == 1).findFirst().orElseThrow().getUniMedida());
    }

    @Test
    @DisplayName("el pedido en linea valida y descuenta la existencia")
    void pedidoEnLineaValidaLaExistencia() throws Exception {
        Producto pan = producto(1, "1.00", true, "10");
        when(productoRepository.findById(1)).thenReturn(Optional.of(pan));
        Usuario clienteWeb = Usuario.builder().id(9).nombre("Clienta").build();
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(clienteWeb));
        when(inventarioSucursalService.existenciaProducto(1)).thenReturn(BigDecimal.ZERO);

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarPedido(lineas(1, 1), 9));

        when(inventarioSucursalService.existenciaProducto(1)).thenReturn(new BigDecimal("5"));
        service.registrarPedido(lineas(1, 1), 9);
        verify(inventarioSucursalService).productoEn(pan);
    }

    @Test
    @DisplayName("cancelar un pedido devuelve el producto al inventario")
    void cancelarDevuelveAlInventario() throws Exception {
        Venta venta = pedido("EN_PREPARACION");
        Producto pan = producto(1, "1.00", true);
        when(ventaRepository.buscarParaActualizar(50)).thenReturn(Optional.of(venta));
        when(ventaDetalleRepository.findByVentaId(50)).thenReturn(List.of(
                VentaDetalle.builder().id(1).venta(venta).producto(pan)
                        .cantidad(4).precio(BigDecimal.ONE).subtotal(new BigDecimal("4.00")).build()));
        when(movimientoInventarioService.costoVigenteProducto(10)).thenReturn(new BigDecimal("0.40"));

        service.cambiarEstadoPedido(50, "CANCELADO");

        verify(inventarioSucursalService).productoEn(pan);
    }

    @Test
    @DisplayName("un pedido no salta estados ni vuelve atras")
    void transicionInvalida() {
        when(ventaRepository.buscarParaActualizar(50)).thenReturn(Optional.of(pedido("ENTREGADO")));

        assertThrows(ConflictoException.class, () -> service.cambiarEstadoPedido(50, "PENDIENTE"));
    }

    @Test
    @DisplayName("una venta de mostrador no cambia de estado como pedido")
    void mostradorNoCambiaEstado() {
        Venta venta = pedido("COMPLETADA");
        venta.setTipo(VentaService.TIPO_MOSTRADOR);
        when(ventaRepository.buscarParaActualizar(50)).thenReturn(Optional.of(venta));

        assertThrows(ConflictoException.class, () -> service.cambiarEstadoPedido(50, "CANCELADO"));
    }

    @Test
    @DisplayName("cancelar un pedido devuelve el producto al inventario y queda en el historial")
    void cancelarDevuelveInventario() throws Exception {
        Venta venta = pedido("EN_PREPARACION");
        when(ventaRepository.buscarParaActualizar(50)).thenReturn(Optional.of(venta));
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

        CorteCajaResponse corte = service.corte(LocalDate.of(2026, 10, 10), 7, false);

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

        CorteCajaResponse corte = service.corte(LocalDate.of(2026, 10, 10), 7, false);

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

    @Test
    @DisplayName("HU-35: la venta guarda el metodo de pago y el cambio")
    void mostradorGuardaPago() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        RegistroVentaRequest request = lineas(1, 3);
        request.setMetodoPago("EFECTIVO");
        request.setEfectivoRecibido(new BigDecimal("10.00"));

        VentaResponse venta = service.registrarMostrador(request, 7);

        assertEquals("EFECTIVO", venta.getMetodoPago());
        assertMonto("4.00", venta.getCambio());
    }

    @Test
    @DisplayName("HU-35: si lo recibido no alcanza no se registra ni se mueve inventario")
    void mostradorRechazaPagoInsuficiente() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        RegistroVentaRequest request = lineas(1, 3);
        request.setEfectivoRecibido(new BigDecimal("5.00"));

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarMostrador(request, 7));
        verify(ventaRepository, never()).save(any());
        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("HU-41: avanzar con un gesto recorre recibido, confirmado, en produccion, listo y en espera de retiro")
    void avanzarRetiro() throws Exception {
        Venta venta = pedido("PENDIENTE");
        venta.setModalidad("RETIRO");
        when(ventaRepository.buscarParaActualizar(50)).thenReturn(Optional.of(venta));

        assertEquals("CONFIRMADO", service.avanzarPedido(50, 3).getEstado());
        assertEquals("EN_PREPARACION", service.avanzarPedido(50, 3).getEstado());
        assertEquals("LISTO", service.avanzarPedido(50, 3).getEstado());
        VentaResponse espera = service.avanzarPedido(50, 3);
        assertEquals("EN_ESPERA_RETIRO", espera.getEstado());
        assertEquals("ENTREGADO", espera.getSiguienteEstado());
        assertEquals("ENTREGADO", service.avanzarPedido(50, 3).getEstado());
        assertThrows(ConflictoException.class, () -> service.avanzarPedido(50, 3));

        ArgumentCaptor<PedidoEstado> historial = ArgumentCaptor.forClass(PedidoEstado.class);
        verify(pedidoEstadoRepository, times(5)).save(historial.capture());
        verify(usuarioRepository, times(5)).getReferenceById(3);
        verify(notificador, times(5)).cambioDeEstado(venta);
    }

    @Test
    @DisplayName("HU-41: un pedido con entrega pasa de listo a en ruta y no a espera de retiro")
    void listoEnRuta() throws Exception {
        Venta venta = pedido("LISTO");
        venta.setModalidad("ENTREGA");
        when(ventaRepository.buscarParaActualizar(50)).thenReturn(Optional.of(venta));

        assertThrows(ConflictoException.class, () -> service.cambiarEstadoPedido(50, "EN_ESPERA_RETIRO", 3));
        assertThrows(ConflictoException.class, () -> service.cambiarEstadoPedido(50, "ENTREGADO", 3));
        assertEquals("EN_RUTA", service.cambiarEstadoPedido(50, "EN_RUTA", 3).getEstado());
    }

    private ues.edu.sv.panaderia.modelo.entity.Rol rol(String nombre) {
        return ues.edu.sv.panaderia.modelo.entity.Rol.builder().nombre(nombre).build();
    }

    @Test
    @DisplayName("HU-55: el encargo de un producto normal queda marcado y no descuenta hasta estar listo")
    void encargoProductoNormal() throws Exception {
        cliente.setActivo(true);
        cliente.setRol(rol("CLIENTE"));
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        ArgumentCaptor<Venta> guardada = ArgumentCaptor.forClass(Venta.class);

        service.registrarEncargo(lineas(1, 2), 7, 3);

        verify(ventaRepository).save(guardada.capture());
        assertEquals(VentaService.TIPO_ENCARGO, guardada.getValue().getTipo());
        assertEquals(Boolean.TRUE, guardada.getValue().getEncargo());
        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
        verify(usuarioRepository).getReferenceById(3);
        verify(notificador).pedidoRecibido(any(Venta.class));
    }

    @Test
    @DisplayName("HU-55: cancelar un encargo sin producir no suma inventario")
    void cancelarEncargoNoSuma() throws Exception {
        Venta venta = pedido("PENDIENTE");
        venta.setTipo(VentaService.TIPO_ENCARGO);
        venta.setEncargo(false);
        VentaDetalle linea = VentaDetalle.builder().venta(venta).producto(producto(1, "2.00", true)).cantidad(2)
                .precio(new BigDecimal("2.00")).subtotal(new BigDecimal("4.00")).build();
        when(ventaRepository.buscarParaActualizar(50)).thenReturn(Optional.of(venta));
        when(ventaDetalleRepository.findByVentaId(50)).thenReturn(List.of(linea));

        service.cambiarEstadoPedido(50, "CANCELADO", 3);

        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("HU-55: el encargo solo se registra a nombre de un cliente activo")
    void encargoSoloParaClientes() {
        cliente.setActivo(true);
        cliente.setRol(rol("CAJERO"));

        assertThrows(SolicitudInvalidaException.class, () -> service.registrarEncargo(lineas(1, 2), 7, 3));
    }

    @Test
    @DisplayName("Las salidas de inventario de una venta van en orden de producto")
    void salidasEnOrden() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        when(productoRepository.findById(2)).thenReturn(Optional.of(producto(2, "3.00", true)));
        ArgumentCaptor<MovimientoProductoRequest> salidas = ArgumentCaptor.forClass(MovimientoProductoRequest.class);

        service.registrarPedido(lineas(2, 1, 1, 1), 7);

        verify(movimientoInventarioService, times(2)).crear(salidas.capture());
        assertEquals(10, salidas.getAllValues().get(0).getInventarioId());
        assertEquals(20, salidas.getAllValues().get(1).getInventarioId());
    }

    @Test
    @DisplayName("HU-39: el pedido guarda entrega, fecha, direccion y medio de pago, y avisa por correo")
    void pedidoConEntrega() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        RegistroVentaRequest request = lineas(1, 2);
        request.setModalidad("entrega");
        request.setDireccionEntrega(" Col. Escalón, casa 4 ");
        request.setFechaProgramada(java.time.LocalDateTime.of(2026, 10, 11, 9, 30));
        request.setMetodoPago("TARJETA");

        VentaResponse pedido = service.registrarPedido(request, 7);

        assertEquals("ENTREGA", pedido.getModalidad());
        assertEquals("Col. Escalón, casa 4", pedido.getDireccionEntrega());
        assertEquals("TARJETA", pedido.getMetodoPago());
        assertEquals("CONFIRMADO", pedido.getSiguienteEstado());
        verify(notificador).pedidoRecibido(any(Venta.class));
    }

    @Test
    @DisplayName("HU-39: la entrega exige direccion y la fecha no puede ser pasada")
    void pedidoEntregaInvalida() {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));
        RegistroVentaRequest sinDireccion = lineas(1, 1);
        sinDireccion.setModalidad("ENTREGA");
        assertThrows(SolicitudInvalidaException.class, () -> service.registrarPedido(sinDireccion, 7));

        RegistroVentaRequest pasada = lineas(1, 1);
        pasada.setFechaProgramada(java.time.LocalDateTime.of(2026, 10, 1, 9, 0));
        assertThrows(SolicitudInvalidaException.class, () -> service.registrarPedido(pasada, 7));

        RegistroVentaRequest otra = lineas(1, 1);
        otra.setModalidad("DRON");
        assertThrows(SolicitudInvalidaException.class, () -> service.registrarPedido(otra, 7));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("HU-42: el seguimiento exige el correo de la cuenta y no muestra al personal")
    void seguimiento() {
        Usuario ana = Usuario.builder().id(7).nombre("Ana").email("ana@correo.com").build();
        Venta venta = pedido("CONFIRMADO");
        venta.setUsuario(ana);
        when(ventaRepository.findById(50)).thenReturn(Optional.of(venta));
        when(pedidoEstadoRepository.findByVentaIdOrderByFechaAscIdAsc(50)).thenReturn(List.of(
                PedidoEstado.builder().id(1).venta(venta).estado("PENDIENTE").usuario(ana).build(),
                PedidoEstado.builder().id(2).venta(venta).estado("CONFIRMADO")
                        .usuario(Usuario.builder().id(3).nombre("Despacho").build()).build()));

        VentaResponse consulta = service.seguimiento(50, " ANA@correo.com");
        assertEquals(2, consulta.getHistorial().size());
        assertEquals(null, consulta.getHistorial().get(1).getUsuario());

        assertThrows(RecursoNoEncontradoException.class, () -> service.seguimiento(50, "otra@correo.com"));
    }
}
