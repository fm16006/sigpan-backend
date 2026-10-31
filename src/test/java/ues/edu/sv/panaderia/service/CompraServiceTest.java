package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.config.TipoDocumentoCompra;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.CompraLineaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CompraRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CompraResponse;
import ues.edu.sv.panaderia.modelo.entity.Compra;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Proveedor;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.CompraMapper;
import ues.edu.sv.panaderia.repository.CompraDetalleRepository;
import ues.edu.sv.panaderia.repository.CompraRepository;
import ues.edu.sv.panaderia.modelo.entity.UnidadMateriaPrima;
import ues.edu.sv.panaderia.repository.UnidadMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.ProveedorRepository;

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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompraServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 10, 19);

    @Mock
    private CompraRepository compraRepository;

    @Mock
    private CompraDetalleRepository compraDetalleRepository;

    @Mock
    private ProveedorRepository proveedorRepository;

    @Mock
    private MateriaPrimaRepository materiaPrimaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    @Mock
    private MovimientoInventarioService movimientoInventarioService;

    @Mock
    private LogService logService;

    @Mock
    private UnidadMateriaPrimaRepository unidadRepository;

    private static final Sucursal PRINCIPAL = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();

    private CompraService service;
    private Proveedor molinos;
    private MateriaPrima harina;
    private Producto gaseosa;

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-10-19T15:00:00Z"), ZoneId.of("America/El_Salvador"));
        service = new CompraService(compraRepository, compraDetalleRepository, proveedorRepository,
                materiaPrimaRepository, productoRepository, inventarioSucursalService,
                movimientoInventarioService, new CompraMapper(), logService,
                new ObjectMapper().findAndRegisterModules(), reloj, unidadRepository);

        molinos = Proveedor.builder().id(4).nombre("Molinos del Sur").contacto("Ana")
                .telefono("1").email("a@b.c").build();
        harina = MateriaPrima.builder().id(5).nombre("Harina").unidadMedida("kg").build();
        gaseosa = Producto.builder().id(8).nombre("Gaseosa").unidadVenta("botella")
                .tipo(TipoProducto.REVENTA).build();

        lenient().when(inventarioSucursalService.principal()).thenReturn(PRINCIPAL);
        lenient().when(proveedorRepository.findById(4)).thenReturn(Optional.of(molinos));
        lenient().when(compraRepository.saveAndFlush(any())).thenAnswer(i -> {
            Compra c = i.getArgument(0);
            c.setId(100);
            return c;
        });
    }

    private CompraRequest solicitud(CompraLineaRequest... lineas) {
        return CompraRequest.builder().proveedorId(4).tipoDocumento(TipoDocumentoCompra.FACTURA)
                .numeroDocumento(" F-0001 ").fecha(HOY).lineas(List.of(lineas)).build();
    }

    private CompraLineaRequest lineaInsumo(String cantidad, String costo) {
        return CompraLineaRequest.builder().materiaPrimaId(5)
                .cantidad(new BigDecimal(cantidad)).costoUnitario(new BigDecimal(costo)).build();
    }

    private CompraLineaRequest lineaProducto(String cantidad, String costo) {
        return CompraLineaRequest.builder().productoId(8)
                .cantidad(new BigDecimal(cantidad)).costoUnitario(new BigDecimal(costo)).build();
    }

    private void inventarios() {
        when(materiaPrimaRepository.findById(5)).thenReturn(Optional.of(harina));
        when(inventarioSucursalService.materiaEn(harina))
                .thenReturn(InventarioMateriaPrima.builder().id(50).materiaPrima(harina).sucursal(PRINCIPAL).build());
        when(productoRepository.findById(8)).thenReturn(Optional.of(gaseosa));
        when(inventarioSucursalService.productoEn(gaseosa))
                .thenReturn(InventarioProducto.builder().id(80).producto(gaseosa).sucursal(PRINCIPAL).build());
    }

    @Test
    @DisplayName("Registrar una compra crea una ENTRADA por línea con costo, documento y total")
    void registraEntradasPorLinea() throws Exception {
        inventarios();

        CompraResponse respuesta = service.registrar(solicitud(
                lineaInsumo("10", "1.2500"), lineaProducto("24", "0.4000")));

        ArgumentCaptor<MovimientoInventarioRequest> insumo = ArgumentCaptor.forClass(MovimientoInventarioRequest.class);
        verify(movimientoInventarioService).crear(insumo.capture());
        assertEquals(50, insumo.getValue().getInventarioId());
        assertEquals("ENTRADA", insumo.getValue().getTipo());
        assertEquals("FACTURA F-0001", insumo.getValue().getDocumento());
        assertEquals(0, new BigDecimal("1.25").compareTo(insumo.getValue().getCostoInicial()));

        ArgumentCaptor<MovimientoProductoRequest> producto = ArgumentCaptor.forClass(MovimientoProductoRequest.class);
        verify(movimientoInventarioService).crear(producto.capture());
        assertEquals(80, producto.getValue().getInventarioId());
        assertEquals("FACTURA F-0001", producto.getValue().getDocumento());
        assertEquals(0, new BigDecimal("24").compareTo(producto.getValue().getCantidad()));

        assertEquals(0, new BigDecimal("22.10").compareTo(respuesta.getTotal()));
        assertEquals(2, respuesta.getLineas().size());
        assertEquals("F-0001", respuesta.getNumeroDocumento());
        verify(logService).guardar(any(String.class), any(String.class), any(String.class));
    }

    @Test
    @DisplayName("HU-65/66: la compra en quintales entra en libras con lote y vencimiento")
    void unidadAlternaYLote() throws Exception {
        when(materiaPrimaRepository.findById(5)).thenReturn(Optional.of(harina));
        when(inventarioSucursalService.materiaEn(harina))
                .thenReturn(InventarioMateriaPrima.builder().id(50).materiaPrima(harina).sucursal(PRINCIPAL).build());
        when(unidadRepository.findById(3)).thenReturn(Optional.of(UnidadMateriaPrima.builder()
                .id(3).materiaPrima(harina).nombre("quintal").factor(new BigDecimal("100")).build()));
        CompraLineaRequest linea = lineaInsumo("2", "45.00");
        linea.setUnidadId(3);
        linea.setLote("L-77");
        linea.setFechaVencimiento(HOY.plusDays(60));

        CompraResponse respuesta = service.registrar(solicitud(linea));

        ArgumentCaptor<MovimientoInventarioRequest> entrada = ArgumentCaptor.forClass(MovimientoInventarioRequest.class);
        verify(movimientoInventarioService).crear(entrada.capture());
        assertEquals(0, new BigDecimal("200").compareTo(entrada.getValue().getCantidad()));
        assertEquals(0, new BigDecimal("0.45").compareTo(entrada.getValue().getCostoInicial()));
        assertEquals("L-77", entrada.getValue().getLote());
        assertEquals(0, new BigDecimal("90.00").compareTo(respuesta.getTotal()));
        assertEquals("quintal", respuesta.getLineas().get(0).getUnidadCompra());
    }

    @Test
    @DisplayName("HU-65: el vencimiento no puede ser anterior a la compra")
    void vencimientoAnterior() {
        when(compraRepository.existsByProveedorIdAndNumeroDocumento(4, "F-0001")).thenReturn(false);
        CompraLineaRequest linea = lineaInsumo("1", "1");
        linea.setFechaVencimiento(HOY.minusDays(1));

        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(solicitud(linea)));
    }

    @Test
    @DisplayName("Un documento ya registrado para el proveedor responde 409 y no mueve inventario")
    void documentoDuplicado() throws Exception {
        when(compraRepository.existsByProveedorIdAndNumeroDocumento(4, "F-0001")).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> service.registrar(solicitud(lineaInsumo("1", "1"))));

        assertTrue(error.getMessage().contains("F-0001"));
        verify(compraRepository, never()).saveAndFlush(any());
        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
    }

    @Test
    @DisplayName("Un proveedor inactivo no admite compras")
    void proveedorInactivo() {
        molinos.setActivo(false);

        assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(solicitud(lineaInsumo("1", "1"))));
        verify(compraRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Una compra con fecha futura se rechaza")
    void fechaFutura() {
        CompraRequest request = solicitud(lineaInsumo("1", "1"));
        request.setFecha(HOY.plusDays(1));

        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(request));
    }

    @Test
    @DisplayName("Una línea debe indicar una materia prima o un producto, no ambos ni ninguno")
    void lineaConAmbosOIngunItem() {
        CompraLineaRequest ambos = CompraLineaRequest.builder().materiaPrimaId(5).productoId(8)
                .cantidad(BigDecimal.ONE).costoUnitario(BigDecimal.ONE).build();
        CompraLineaRequest ninguno = CompraLineaRequest.builder()
                .cantidad(BigDecimal.ONE).costoUnitario(BigDecimal.ONE).build();

        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(solicitud(ambos)));
        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(solicitud(ninguno)));
        verify(compraRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Solo se compran productos de reventa")
    void productoElaboradoSeRechaza() {
        Producto pan = Producto.builder().id(8).nombre("Pan").build();
        when(productoRepository.findById(8)).thenReturn(Optional.of(pan));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.registrar(solicitud(lineaProducto("1", "1"))));

        assertTrue(error.getMessage().contains("reventa"));
        verify(compraRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Una compra sin líneas se rechaza")
    void sinLineas() {
        assertThrows(SolicitudInvalidaException.class, () -> service.registrar(solicitud()));
    }

    @Test
    @DisplayName("Las últimas compras piden exactamente un filtro")
    void ultimasExigeUnFiltro() {
        assertThrows(SolicitudInvalidaException.class, () -> service.ultimas(null, null, 5));
        assertThrows(SolicitudInvalidaException.class, () -> service.ultimas(5, 8, 5));
    }

    @Test
    @DisplayName("Las últimas compras limitan la cantidad solicitada")
    void ultimasLimita() {
        when(compraDetalleRepository.ultimasDeMateriaPrima(any(), any())).thenReturn(List.of());

        service.ultimas(5, null, 1000);

        ArgumentCaptor<org.springframework.data.domain.Pageable> pagina =
                ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(compraDetalleRepository, times(1)).ultimasDeMateriaPrima(any(), pagina.capture());
        assertEquals(50, pagina.getValue().getPageSize());
    }

    @Test
    @DisplayName("El rango de fechas invertido se rechaza")
    void rangoInvertido() {
        assertThrows(SolicitudInvalidaException.class,
                () -> service.listar(null, HOY, HOY.minusDays(1), null));
    }
}
