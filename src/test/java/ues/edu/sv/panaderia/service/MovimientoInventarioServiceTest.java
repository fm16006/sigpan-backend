package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.MovimientoProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.MovimientoInventarioMapper;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MovimientoProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MovimientoInventarioServiceTest {

    @Mock
    private MovimientoInventarioRepository movimientoRepository;

    @Mock
    private InventarioMateriaPrimaRepository inventarioRepository;

    @Mock
    private MovimientoProductoRepository movimientoProductoRepository;

    @Mock
    private InventarioProductoRepository inventarioProductoRepository;

    @Mock
    private LogService logService;

    @Mock
    private EntityManager entityManager;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    @Mock
    private MateriaPrimaRepository materiaPrimaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private LoteService loteService;

    private MovimientoInventarioService service;

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();

    @BeforeEach
    void preparar() {
        service = new MovimientoInventarioService(
                movimientoRepository,
                inventarioRepository,
                movimientoProductoRepository,
                inventarioProductoRepository,
                new MovimientoInventarioMapper(),
                logService,
                new ObjectMapper().findAndRegisterModules(),
                entityManager,
                inventarioSucursalService,
                materiaPrimaRepository,
                productoRepository,
                loteService
        );
    }

    @Test
    @DisplayName("El costo promedio pondera con el saldo en existencia, no con el ultimo movimiento")
    void costoPromedioUsaSaldo() {
        BigDecimal costo = MovimientoInventarioService.costoPromedio(
                new BigDecimal("10"), new BigDecimal("1.00"),
                new BigDecimal("10"), new BigDecimal("2.00"));

        assertEquals(0, new BigDecimal("1.50").compareTo(costo));
    }

    @Test
    @DisplayName("Con saldo cero el costo vigente es el de la entrada")
    void costoPromedioSinSaldo() {
        BigDecimal costo = MovimientoInventarioService.costoPromedio(
                BigDecimal.ZERO, new BigDecimal("3.00"),
                new BigDecimal("5"), new BigDecimal("1.25"));

        assertEquals(0, new BigDecimal("1.25").compareTo(costo));
    }

    @Test
    @DisplayName("Una entrada despues de una salida usa el saldo restante")
    void entradaTrasSalida() throws Exception {
        InventarioMateriaPrima inventario = inventario("10");
        MovimientoInventario ultimaSalida = MovimientoInventario.builder()
                .tipo("SALIDA").cantidad(new BigDecimal("90"))
                .costoInicial(new BigDecimal("1.00")).costoFinal(new BigDecimal("1.00")).build();

        when(inventarioRepository.findById(1)).thenReturn(Optional.of(inventario));
        when(movimientoRepository.findLastMovimientoByInventarioId(eq(1), any()))
                .thenReturn(List.of(ultimaSalida));

        service.crear(MovimientoInventarioRequest.builder()
                .inventarioId(1).tipo("ENTRADA").documento("FAC-001")
                .cantidad(new BigDecimal("10")).costoInicial(new BigDecimal("2.00")).build());

        ArgumentCaptor<MovimientoInventario> guardado = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientoRepository).save(guardado.capture());
        assertEquals(0, new BigDecimal("1.50").compareTo(guardado.getValue().getCostoFinal()));
        assertEquals(0, new BigDecimal("20").compareTo(inventario.getCantidad()));
    }

    @Test
    @DisplayName("Una entrada sin costo se rechaza")
    void entradaSinCosto() {
        assertThrows(SolicitudInvalidaException.class, () -> service.crear(
                MovimientoInventarioRequest.builder()
                        .inventarioId(1).tipo("ENTRADA").cantidad(BigDecimal.ONE).build()));
    }

    @Test
    @DisplayName("Una entrada de insumos sin documento se rechaza")
    void entradaSinDocumento() {
        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class, () -> service.crear(
                MovimientoInventarioRequest.builder()
                        .inventarioId(1).tipo("ENTRADA").cantidad(BigDecimal.ONE)
                        .costoInicial(BigDecimal.ONE).documento("   ").build()));

        assertEquals("El número de documento es obligatorio para una entrada", error.getMessage());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Una salida de insumos no requiere documento")
    void salidaSinDocumento() throws Exception {
        when(inventarioRepository.findById(1)).thenReturn(Optional.of(inventario("10")));
        when(movimientoRepository.findLastMovimientoByInventarioId(eq(1), any())).thenReturn(List.of());

        service.crear(MovimientoInventarioRequest.builder()
                .inventarioId(1).tipo("SALIDA").cantidad(BigDecimal.ONE).build());

        verify(movimientoRepository).save(any());
    }

    @Test
    @DisplayName("Una salida mayor al saldo indica el insumo y lo disponible")
    void salidaSinSaldo() {
        when(inventarioRepository.findById(1)).thenReturn(Optional.of(inventario("2")));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.crear(MovimientoInventarioRequest.builder()
                        .inventarioId(1).tipo("SALIDA").cantidad(new BigDecimal("5")).build()));

        assertTrue(error.getMessage().contains("Harina"));
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Una segunda entrada de producto terminado no rompe por el tipo del movimiento")
    void segundaEntradaDeProducto() throws Exception {
        InventarioProducto inventario = InventarioProducto.builder()
                .id(3).cantidad(new BigDecimal("12"))
                .producto(Producto.builder().id(9).nombre("Pan frances").build())
                .build();
        MovimientoProducto anterior = MovimientoProducto.builder()
                .tipo("ENTRADA").cantidad(new BigDecimal("12"))
                .costoInicial(new BigDecimal("0.10")).costoFinal(new BigDecimal("0.10")).build();

        when(inventarioProductoRepository.findById(3)).thenReturn(Optional.of(inventario));
        when(movimientoProductoRepository.findLastMovimientoByInventarioId(eq(3), any()))
                .thenReturn(List.of(anterior));

        service.crear(MovimientoProductoRequest.builder()
                .inventarioId(3).tipo("ENTRADA")
                .cantidad(new BigDecimal("12")).costoInicial(new BigDecimal("0.20")).build());

        ArgumentCaptor<MovimientoProducto> guardado = ArgumentCaptor.forClass(MovimientoProducto.class);
        verify(movimientoProductoRepository).save(guardado.capture());
        assertEquals(0, new BigDecimal("0.15").compareTo(guardado.getValue().getCostoFinal()));
    }

    @Test
    @DisplayName("La entrada de un producto de reventa guarda el documento y promedia el costo de las compras")
    void entradaDeProductoGuardaDocumento() throws Exception {
        InventarioProducto inventario = InventarioProducto.builder()
                .id(3).cantidad(new BigDecimal("24"))
                .producto(Producto.builder().id(9).nombre("Gaseosa").build())
                .build();
        MovimientoProducto anterior = MovimientoProducto.builder()
                .tipo("ENTRADA").cantidad(new BigDecimal("24"))
                .costoInicial(new BigDecimal("0.40")).costoFinal(new BigDecimal("0.40")).build();

        when(inventarioProductoRepository.findById(3)).thenReturn(Optional.of(inventario));
        when(movimientoProductoRepository.findLastMovimientoByInventarioId(eq(3), any()))
                .thenReturn(List.of(anterior));

        service.crear(MovimientoProductoRequest.builder()
                .inventarioId(3).tipo("ENTRADA").documento("  CCF 77 ")
                .cantidad(new BigDecimal("24")).costoInicial(new BigDecimal("0.60")).build());

        ArgumentCaptor<MovimientoProducto> guardado = ArgumentCaptor.forClass(MovimientoProducto.class);
        verify(movimientoProductoRepository).save(guardado.capture());
        assertEquals("CCF 77", guardado.getValue().getDocumento());
        assertEquals(0, new BigDecimal("0.50").compareTo(guardado.getValue().getCostoFinal()));
    }

    @Test
    @DisplayName("Un movimiento por materia prima abre su inventario (en la principal) y lo mueve")
    void movimientoPorMateria() throws Exception {
        MateriaPrima harina = MateriaPrima.builder().id(5).nombre("Harina").unidadMedida("kg").build();
        InventarioMateriaPrima abierto = InventarioMateriaPrima.builder().id(77).materiaPrima(harina)
                .sucursal(principal).cantidad(BigDecimal.ZERO).build();
        when(materiaPrimaRepository.findById(5)).thenReturn(Optional.of(harina));
        when(inventarioSucursalService.materiaEn(harina)).thenReturn(abierto);
        when(movimientoRepository.findLastMovimientoByInventarioId(eq(77), any())).thenReturn(List.of());

        service.crear(MovimientoInventarioRequest.builder()
                .materiaPrimaId(5).tipo("ENTRADA").documento("FAC-9")
                .cantidad(new BigDecimal("8")).costoInicial(new BigDecimal("1.25")).build());

        ArgumentCaptor<MovimientoInventario> guardado = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientoRepository).save(guardado.capture());
        assertEquals(principal, guardado.getValue().getSucursal());
        assertEquals(0, new BigDecimal("8").compareTo(abierto.getCantidad()));
        verify(inventarioRepository, never()).findById(any());
    }

    @Test
    @DisplayName("Un movimiento sin inventario ni materia prima se rechaza")
    void movimientoSinInventarioNiArticulo() {
        assertThrows(SolicitudInvalidaException.class, () -> service.crear(
                MovimientoInventarioRequest.builder().tipo("SALIDA").cantidad(BigDecimal.ONE).build()));
        assertThrows(SolicitudInvalidaException.class, () -> service.crear(
                MovimientoProductoRequest.builder().tipo("SALIDA").cantidad(BigDecimal.ONE).build()));
    }

    @Test
    @DisplayName("El movimiento hereda la sucursal de su inventario")
    void movimientoHeredaSucursal() throws Exception {
        InventarioMateriaPrima inventario = inventario("10");
        inventario.setSucursal(principal);
        when(inventarioRepository.findById(1)).thenReturn(Optional.of(inventario));
        when(movimientoRepository.findLastMovimientoByInventarioId(eq(1), any())).thenReturn(List.of());

        service.crear(MovimientoInventarioRequest.builder()
                .inventarioId(1).tipo("SALIDA").cantidad(BigDecimal.ONE).build());

        ArgumentCaptor<MovimientoInventario> guardado = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientoRepository).save(guardado.capture());
        assertEquals(principal, guardado.getValue().getSucursal());
    }

    @Test
    @DisplayName("El kardex de una materia prima trae todos sus movimientos")
    void kardexDeMateria() {
        when(movimientoRepository.findByMateriaPrima(5)).thenReturn(List.of());

        service.listarPorMateriaPrima(5);

        verify(movimientoRepository).findByMateriaPrima(5);
    }

    @Test
    @DisplayName("Un ajuste manual de insumos registra AJUSTE_INVENTARIO con saldo anterior y posterior")
    void ajusteManualRegistraSaldos() throws Exception {
        when(inventarioRepository.findById(1)).thenReturn(Optional.of(inventario("10")));
        when(movimientoRepository.findLastMovimientoByInventarioId(eq(1), any())).thenReturn(List.of());

        service.registrarAjuste(MovimientoInventarioRequest.builder()
                .inventarioId(1).tipo("ENTRADA").documento("AJ-001").motivo("Conteo")
                .cantidad(new BigDecimal("5")).costoInicial(new BigDecimal("2.00")).build());

        verify(logService).registrarCambio(eq("AJUSTE_INVENTARIO"), anyString(),
                eq(new BigDecimal("10")), eq(new BigDecimal("15")));
        verify(logService, never()).guardar(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Un movimiento automatico no se registra como ajuste de inventario")
    void movimientoAutomaticoNoEsAjuste() throws Exception {
        when(inventarioRepository.findById(1)).thenReturn(Optional.of(inventario("10")));
        when(movimientoRepository.findLastMovimientoByInventarioId(eq(1), any())).thenReturn(List.of());

        service.crear(MovimientoInventarioRequest.builder()
                .inventarioId(1).tipo("SALIDA").cantidad(BigDecimal.ONE).build());

        verify(logService, never()).registrarCambio(anyString(), anyString(), any(), any());
        verify(logService).guardar(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("HU-14: la merma exige motivo y ser salida, y queda con su clase y lotes")
    void mermaConMotivo() throws Exception {
        assertThrows(SolicitudInvalidaException.class, () -> service.registrarAjuste(MovimientoInventarioRequest.builder()
                .inventarioId(1).tipo("SALIDA").clase("MERMA").cantidad(BigDecimal.ONE).build()));
        assertThrows(SolicitudInvalidaException.class, () -> service.registrarAjuste(MovimientoInventarioRequest.builder()
                .inventarioId(1).tipo("ENTRADA").clase("MERMA").motivo("x").cantidad(BigDecimal.ONE).build()));

        when(inventarioRepository.findById(1)).thenReturn(Optional.of(inventario("10")));
        when(movimientoRepository.findLastMovimientoByInventarioId(eq(1), any())).thenReturn(List.of());
        when(loteService.salida(any(), eq(new BigDecimal("2")))).thenReturn("lote A x 2");

        var respuesta = service.registrarAjuste(MovimientoInventarioRequest.builder()
                .inventarioId(1).tipo("SALIDA").clase("merma").motivo(" Se quemo ")
                .cantidad(new BigDecimal("2")).build());

        assertEquals("MERMA", respuesta.getClase());
        assertEquals("lote A x 2", respuesta.getLotes());
        assertEquals("Se quemo", respuesta.getMotivo());
    }

    @Test
    @DisplayName("HU-21: la merma de proceso que no saca valor deja su costo en lo que queda")
    void mermaDeProcesoAbsorbida() {
        // 200 a $0.05 = $10; salen 10 sin valor: $10 entre 190.
        assertEquals(0, new BigDecimal("0.0526").compareTo(MovimientoInventarioService.costoTrasMerma(
                new BigDecimal("200"), new BigDecimal("0.05"), new BigDecimal("10"), BigDecimal.ZERO)));
        // Si sale con su costo, lo que queda conserva el suyo.
        assertEquals(0, new BigDecimal("0.0500").compareTo(MovimientoInventarioService.costoTrasMerma(
                new BigDecimal("200"), new BigDecimal("0.05"), new BigDecimal("10"), new BigDecimal("0.05"))));
        // Si no queda nada sigue el costo vigente.
        assertEquals(0, new BigDecimal("0.05").compareTo(MovimientoInventarioService.costoTrasMerma(
                new BigDecimal("10"), new BigDecimal("0.05"), new BigDecimal("10"), BigDecimal.ZERO)));
    }

    @Test
    @DisplayName("HU-21: la salida MERMA_PROCESO de producto guarda su clase y el costo que absorbe lo que queda")
    void salidaMermaDeProcesoDeProducto() throws Exception {
        InventarioProducto inventario = InventarioProducto.builder()
                .id(3).cantidad(new BigDecimal("200"))
                .producto(Producto.builder().id(9).nombre("Pan frances").build())
                .build();
        MovimientoProducto entrada = MovimientoProducto.builder()
                .tipo("ENTRADA").cantidad(new BigDecimal("200"))
                .costoInicial(new BigDecimal("0.05")).costoFinal(new BigDecimal("0.05")).build();
        when(inventarioProductoRepository.findById(3)).thenReturn(Optional.of(inventario));
        when(movimientoProductoRepository.findLastMovimientoByInventarioId(eq(3), any()))
                .thenReturn(List.of(entrada));

        var respuesta = service.crear(MovimientoProductoRequest.builder()
                .inventarioId(3).tipo("SALIDA").clase(MovimientoInventarioService.MERMA_PROCESO)
                .cantidad(new BigDecimal("10")).costoInicial(BigDecimal.ZERO).motivo("Produccion #7: merma de proceso")
                .build());

        assertEquals("MERMA_PROCESO", respuesta.getClase());
        assertEquals(0, BigDecimal.ZERO.compareTo(respuesta.getCostoInicial()));
        assertEquals(0, new BigDecimal("0.0526").compareTo(respuesta.getCostoFinal()));
        assertEquals(0, new BigDecimal("190").compareTo(inventario.getCantidad()));
    }

    @Test
    @DisplayName("HU-14: un ajuste manual de producto es MERMA o AJUSTE; las clases de produccion no se aceptan")
    void claseManualDeProducto() throws Exception {
        assertThrows(SolicitudInvalidaException.class, () -> service.registrarAjuste(MovimientoProductoRequest.builder()
                .inventarioId(3).tipo("SALIDA").clase("MERMA_PROCESO").cantidad(BigDecimal.ONE).build()));
        assertThrows(SolicitudInvalidaException.class, () -> service.registrarAjuste(MovimientoProductoRequest.builder()
                .inventarioId(3).tipo("ENTRADA").clase("MERMA").cantidad(BigDecimal.ONE)
                .costoInicial(BigDecimal.ONE).build()));

        InventarioProducto inventario = InventarioProducto.builder()
                .id(3).cantidad(new BigDecimal("12"))
                .producto(Producto.builder().id(9).nombre("Pan frances").build())
                .build();
        when(inventarioProductoRepository.findById(3)).thenReturn(Optional.of(inventario));
        when(movimientoProductoRepository.findLastMovimientoByInventarioId(eq(3), any())).thenReturn(List.of());

        var respuesta = service.registrarAjuste(MovimientoProductoRequest.builder()
                .inventarioId(3).tipo("SALIDA").clase("merma").motivo("Se quemo").cantidad(BigDecimal.ONE).build());

        assertEquals("MERMA", respuesta.getClase());
        verify(logService).registrarCambio(eq("AJUSTE_INVENTARIO"), eq("merma (SALIDA) de Pan frances"),
                eq(new BigDecimal("12")), eq(new BigDecimal("11")));
    }

    private InventarioMateriaPrima inventario(String cantidad) {
        return InventarioMateriaPrima.builder()
                .id(1)
                .cantidad(new BigDecimal(cantidad))
                .materiaPrima(MateriaPrima.builder().id(5).nombre("Harina").unidadMedida("kg").build())
                .build();
    }
}
