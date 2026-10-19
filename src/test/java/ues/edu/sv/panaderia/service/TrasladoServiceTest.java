package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.TrasladoLineaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.TrasladoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoProductoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TrasladoResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Traslado;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.TrasladoMapper;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.TrasladoRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrasladoServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 10, 19);

    @Mock
    private TrasladoRepository trasladoRepository;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    @Mock
    private InventarioMateriaPrimaRepository inventarioMateriaPrimaRepository;

    @Mock
    private InventarioProductoRepository inventarioProductoRepository;

    @Mock
    private MateriaPrimaRepository materiaPrimaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private MovimientoInventarioService movimientoInventarioService;

    @Mock
    private LogService logService;

    private TrasladoService service;

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();
    private final Sucursal norte = Sucursal.builder().id(2).nombre("Norte").codigo("NOR").build();
    private final MateriaPrima harina = MateriaPrima.builder().id(5).nombre("Harina").unidadMedida("kg").build();
    private final Producto gaseosa = Producto.builder().id(8).nombre("Gaseosa").unidadVenta("botella").build();

    private final InventarioMateriaPrima harinaPrincipal = InventarioMateriaPrima.builder().id(50)
            .materiaPrima(harina).sucursal(principal).cantidad(new BigDecimal("10")).build();
    private final InventarioMateriaPrima harinaNorte = InventarioMateriaPrima.builder().id(51)
            .materiaPrima(harina).sucursal(norte).cantidad(BigDecimal.ZERO).build();
    private final InventarioProducto gaseosaPrincipal = InventarioProducto.builder().id(80)
            .producto(gaseosa).sucursal(principal).cantidad(new BigDecimal("6")).build();
    private final InventarioProducto gaseosaNorte = InventarioProducto.builder().id(81)
            .producto(gaseosa).sucursal(norte).cantidad(BigDecimal.ZERO).build();

    @BeforeEach
    void preparar() throws Exception {
        Clock reloj = Clock.fixed(Instant.parse("2026-10-19T15:00:00Z"), ZoneId.of("America/El_Salvador"));
        service = new TrasladoService(trasladoRepository, inventarioSucursalService,
                inventarioMateriaPrimaRepository, inventarioProductoRepository, materiaPrimaRepository,
                productoRepository, usuarioRepository, movimientoInventarioService, new TrasladoMapper(),
                logService, new ObjectMapper().findAndRegisterModules(), reloj);

        lenient().when(inventarioSucursalService.sucursal(1)).thenReturn(principal);
        lenient().when(inventarioSucursalService.sucursal(2)).thenReturn(norte);
        lenient().when(materiaPrimaRepository.findById(5)).thenReturn(Optional.of(harina));
        lenient().when(productoRepository.findById(8)).thenReturn(Optional.of(gaseosa));
        lenient().when(usuarioRepository.findById(3)).thenReturn(
                Optional.of(Usuario.builder().id(3).nombre("Bodeguero").build()));

        lenient().when(inventarioMateriaPrimaRepository.bloquearPorMateriaPrimaYSucursal(5, 1))
                .thenReturn(Optional.of(harinaPrincipal));
        lenient().when(inventarioProductoRepository.bloquearPorProductoYSucursal(8, 1))
                .thenReturn(Optional.of(gaseosaPrincipal));
        lenient().when(inventarioSucursalService.materiaEn(harina, principal)).thenReturn(harinaPrincipal);
        lenient().when(inventarioSucursalService.materiaEn(harina, norte)).thenReturn(harinaNorte);
        lenient().when(inventarioSucursalService.productoEn(gaseosa, principal)).thenReturn(gaseosaPrincipal);
        lenient().when(inventarioSucursalService.productoEn(gaseosa, norte)).thenReturn(gaseosaNorte);

        lenient().when(trasladoRepository.saveAndFlush(any())).thenAnswer(i -> {
            Traslado traslado = i.getArgument(0);
            if (traslado.getId() == null) {
                traslado.setId(123);
            }
            return traslado;
        });
        // El costo promedio del origen: 1.25 la harina, 0.40 la gaseosa
        lenient().when(movimientoInventarioService.crear(any(MovimientoInventarioRequest.class)))
                .thenAnswer(i -> MovimientoInventarioResponse.builder()
                        .costoFinal(new BigDecimal("1.2500")).build());
        lenient().when(movimientoInventarioService.crear(any(MovimientoProductoRequest.class)))
                .thenAnswer(i -> MovimientoProductoResponse.builder()
                        .costoFinal(new BigDecimal("0.4000")).build());
    }

    private TrasladoRequest solicitud(int origen, int destino, TrasladoLineaRequest... lineas) {
        return TrasladoRequest.builder().sucursalOrigenId(origen).sucursalDestinoId(destino)
                .nota("Reposicion semanal").lineas(List.of(lineas)).build();
    }

    private TrasladoLineaRequest insumo(String cantidad) {
        return TrasladoLineaRequest.builder().materiaPrimaId(5).cantidad(new BigDecimal(cantidad)).build();
    }

    private TrasladoLineaRequest producto(String cantidad) {
        return TrasladoLineaRequest.builder().productoId(8).cantidad(new BigDecimal(cantidad)).build();
    }

    @Test
    @DisplayName("un traslado crea una SALIDA en el origen y una ENTRADA en el destino con el mismo documento y costo")
    void trasladoFeliz() throws Exception {
        TrasladoResponse respuesta = service.registrar(solicitud(1, 2, insumo("4"), producto("2")), 3);

        assertEquals("TRA-000123", respuesta.getDocumento());
        assertEquals("Principal", respuesta.getSucursalOrigen());
        assertEquals("Norte", respuesta.getSucursalDestino());
        assertEquals("Bodeguero", respuesta.getUsuario());
        assertEquals(HOY, respuesta.getFecha());
        assertEquals(2, respuesta.getLineas().size());
        assertEquals(0, new BigDecimal("1.25").compareTo(respuesta.getLineas().get(0).getCostoUnitario()));

        ArgumentCaptor<MovimientoInventarioRequest> insumos = ArgumentCaptor.forClass(MovimientoInventarioRequest.class);
        verify(movimientoInventarioService, org.mockito.Mockito.times(2)).crear(insumos.capture());
        MovimientoInventarioRequest salida = insumos.getAllValues().get(0);
        MovimientoInventarioRequest entrada = insumos.getAllValues().get(1);
        assertEquals(50, salida.getInventarioId());
        assertEquals("SALIDA", salida.getTipo());
        assertEquals("TRA-000123", salida.getDocumento());
        assertEquals(51, entrada.getInventarioId());
        assertEquals("ENTRADA", entrada.getTipo());
        assertEquals("TRA-000123", entrada.getDocumento());
        assertEquals(0, new BigDecimal("4").compareTo(entrada.getCantidad()));
        // la entrada lleva el costo promedio que tenia la salida en el origen
        assertEquals(0, new BigDecimal("1.25").compareTo(entrada.getCostoInicial()));

        ArgumentCaptor<MovimientoProductoRequest> productos = ArgumentCaptor.forClass(MovimientoProductoRequest.class);
        verify(movimientoInventarioService, org.mockito.Mockito.times(2)).crear(productos.capture());
        assertEquals(80, productos.getAllValues().get(0).getInventarioId());
        assertEquals(81, productos.getAllValues().get(1).getInventarioId());
        assertEquals("TRA-000123", productos.getAllValues().get(1).getDocumento());
        assertEquals(0, new BigDecimal("0.40").compareTo(productos.getAllValues().get(1).getCostoInicial()));

        verify(logService).guardar(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("la salida se registra antes que la entrada de cada linea")
    void salidaAntesQueEntrada() throws Exception {
        service.registrar(solicitud(1, 2, insumo("1")), 3);

        var orden = inOrder(movimientoInventarioService);
        orden.verify(movimientoInventarioService).crear(
                org.mockito.ArgumentMatchers.argThat((MovimientoInventarioRequest r) -> "SALIDA".equals(r.getTipo())));
        orden.verify(movimientoInventarioService).crear(
                org.mockito.ArgumentMatchers.argThat((MovimientoInventarioRequest r) -> "ENTRADA".equals(r.getTipo())));
    }

    @Test
    @DisplayName("un traslado que dejaria el origen en negativo se rechaza listando lo que falta y no mueve nada")
    void existenciaInsuficiente() throws Exception {
        harinaPrincipal.setCantidad(new BigDecimal("2"));
        gaseosaPrincipal.setCantidad(new BigDecimal("1"));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(solicitud(1, 2, insumo("5"), producto("3")), 3));

        assertTrue(error.getMessage().contains("Principal"), error.getMessage());
        assertTrue(error.getMessage().contains("Harina (disponible 2 kg, requerido 5 kg)"), error.getMessage());
        assertTrue(error.getMessage().contains("Gaseosa (disponible 1, requerido 3)"), error.getMessage());
        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
        verify(trasladoRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("un origen sin inventario del articulo cuenta como existencia cero")
    void origenSinInventario() throws Exception {
        when(inventarioMateriaPrimaRepository.bloquearPorMateriaPrimaYSucursal(5, 2)).thenReturn(Optional.empty());

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(solicitud(2, 1, insumo("1")), 3));

        assertTrue(error.getMessage().contains("disponible 0 kg"), error.getMessage());
    }

    @Test
    @DisplayName("el origen y el destino no pueden ser la misma sucursal")
    void mismoOrigenYDestino() throws Exception {
        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(solicitud(1, 1, insumo("1")), 3));

        assertTrue(error.getMessage().contains("distintas"), error.getMessage());
        verify(trasladoRepository, never()).saveAndFlush(any());
        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
    }

    @Test
    @DisplayName("no se traslada desde ni hacia una sucursal desactivada")
    void sucursalDesactivada() {
        norte.setActivo(false);

        assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(solicitud(1, 2, insumo("1")), 3));
        assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(solicitud(2, 1, insumo("1")), 3));
        norte.setActivo(true);
    }

    @Test
    @DisplayName("una sucursal inexistente responde 404")
    void sucursalInexistente() {
        when(inventarioSucursalService.sucursal(9)).thenThrow(new RecursoNoEncontradoException("La sucursal no existe."));

        assertThrows(RecursoNoEncontradoException.class,
                () -> service.registrar(solicitud(1, 9, insumo("1")), 3));
    }

    @Test
    @DisplayName("la fecha del traslado no puede ser futura")
    void fechaFutura() {
        TrasladoRequest request = solicitud(1, 2, insumo("1"));
        request.setFecha(HOY.plusDays(1));

        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(request, 3));
    }

    @Test
    @DisplayName("cada linea indica una materia prima o un producto, con cantidad positiva")
    void lineasInvalidas() {
        TrasladoLineaRequest ambos = TrasladoLineaRequest.builder().materiaPrimaId(5).productoId(8)
                .cantidad(BigDecimal.ONE).build();
        TrasladoLineaRequest ninguno = TrasladoLineaRequest.builder().cantidad(BigDecimal.ONE).build();
        TrasladoLineaRequest cero = TrasladoLineaRequest.builder().materiaPrimaId(5).cantidad(BigDecimal.ZERO).build();

        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(solicitud(1, 2, ambos), 3));
        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(solicitud(1, 2, ninguno), 3));
        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(solicitud(1, 2, cero), 3));
        assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(TrasladoRequest.builder().sucursalOrigenId(1).sucursalDestinoId(2)
                        .lineas(List.of()).build(), 3));
    }

    @Test
    @DisplayName("las lineas repetidas del mismo articulo se suman antes de validar la existencia")
    void lineasRepetidasSeSuman() {
        // 6 + 6 = 12 > 10 disponibles: cada linea sola alcanzaria, juntas no
        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(solicitud(1, 2, insumo("6"), insumo("6")), 3));

        assertTrue(error.getMessage().contains("requerido 12 kg"), error.getMessage());
    }

    @Test
    @DisplayName("el listado puede filtrarse por sucursal y el detalle inexistente responde 404")
    void listarYBuscar() {
        when(inventarioSucursalService.validarSucursal(2)).thenReturn(2);
        when(trasladoRepository.findDeSucursal(2)).thenReturn(List.of());
        when(trasladoRepository.findById(77)).thenReturn(Optional.empty());

        assertEquals(0, service.listar(2).size());
        assertThrows(RecursoNoEncontradoException.class, () -> service.buscarPorId(77));
    }

    @Test
    @DisplayName("el documento se arma con el id a seis digitos")
    void formatoDeDocumento() {
        assertEquals("TRA-000001", TrasladoService.documentoDe(1));
        assertEquals("TRA-123456", TrasladoService.documentoDe(123456));
    }
}
