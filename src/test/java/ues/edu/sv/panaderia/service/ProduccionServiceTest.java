package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Produccion;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.ProduccionMapper;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.mockito.ArgumentCaptor;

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
class ProduccionServiceTest {

    @Mock
    private ProduccionRepository produccionRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private MovimientoInventarioRepository movimientoInventarioRepository;

    @Mock
    private FormulaRepository formulaRepository;

    @Mock
    private MovimientoInventarioService movimientoInventarioService;

    @Mock
    private LogService logService;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    private ProduccionService service;

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();
    private final Sucursal norte = Sucursal.builder().id(2).nombre("Norte").codigo("NOR").build();

    private Producto producto;
    private Formula formula;
    private MateriaPrima harina;

    @BeforeEach
    void preparar() {
        service = new ProduccionService(
                produccionRepository,
                productoRepository,
                formulaRepository,
                movimientoInventarioService,
                new ProduccionMapper(),
                logService,
                new ObjectMapper().findAndRegisterModules(),
                new CostoFormulaService(formulaRepository, movimientoInventarioRepository),
                new ExplosionMaterialesService(formulaRepository, inventarioSucursalService),
                inventarioSucursalService
        );

        producto = Producto.builder().id(1).nombre("Pan frances")
                .categoria(Categoria.builder().id(1).nombre("Pan").build()).build();

        harina = MateriaPrima.builder().id(5).nombre("Harina").unidadMedida("kg").build();
        // Principal tiene 10 kg de harina; Norte no tiene nada.
        lenient().when(inventarioSucursalService.existenciaMateria(5, 1)).thenReturn(new BigDecimal("10"));
        lenient().when(inventarioSucursalService.existenciaMateria(5, 2)).thenReturn(BigDecimal.ZERO);
        lenient().when(inventarioSucursalService.materiaEn(any(), any())).thenAnswer(i ->
                InventarioMateriaPrima.builder().id(50).materiaPrima(i.getArgument(0))
                        .sucursal(i.getArgument(1)).build());
        lenient().when(inventarioSucursalService.productoEn(any(), any())).thenAnswer(i ->
                InventarioProducto.builder().id(30).producto(i.getArgument(0))
                        .sucursal(i.getArgument(1)).build());
        lenient().when(inventarioSucursalService.sucursalDe(null, null)).thenReturn(principal);
        lenient().when(inventarioSucursalService.sucursalDe(null, 9)).thenReturn(norte);
        lenient().when(inventarioSucursalService.sucursalDe(1, 9)).thenReturn(principal);

        formula = Formula.builder().id(2).nombre("Pan frances base").producto(producto)
                .cantidadProduccion(new BigDecimal("20")).build();
        formula.getDetalles().add(FormulaDetalle.builder().formula(formula)
                .materiaPrima(harina).cantidad(new BigDecimal("2")).build());

        lenient().when(produccionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Pasar a PRODUCION no mueve inventario")
    void enProduccionNoMueveInventario() throws Exception {
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("PENDIENTE", 1)));

        service.cambiarEstado(7, "PRODUCION");

        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("Pasar a TERMINADO descarga insumos y da entrada al producto una sola vez")
    void terminarMueveInventario() throws Exception {
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("PRODUCION", 2)));

        service.cambiarEstado(7, "TERMINADO");

        verify(movimientoInventarioService, times(1)).crear(any(MovimientoInventarioRequest.class));
        verify(movimientoInventarioService, times(1)).crear(any(MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("Una orden terminada o cancelada no cambia de estado")
    void estadosFinales() {
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("TERMINADO", 1)));

        assertThrows(ConflictoException.class, () -> service.cambiarEstado(7, "CANCELADO"));
    }

    @Test
    @DisplayName("Cancelar no mueve inventario")
    void cancelarNoMueveInventario() throws Exception {
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("PENDIENTE", 1)));

        service.cambiarEstado(7, "CANCELADO");

        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
    }

    @Test
    @DisplayName("Un estado inexistente se rechaza")
    void estadoInvalido() {
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("PENDIENTE", 1)));

        assertThrows(SolicitudInvalidaException.class, () -> service.cambiarEstado(7, "LISTO"));
    }

    @Test
    @DisplayName("Si un insumo no alcanza se indica cual y cuanto falta, sin mover inventario")
    void insumoInsuficiente() throws Exception {
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("PENDIENTE", 6)));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.cambiarEstado(7, "TERMINADO"));

        assertTrue(error.getMessage().contains("Harina (faltan 2 kg)"), error.getMessage());
        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
    }

    @Test
    @DisplayName("La formula debe pertenecer al producto de la orden")
    void formulaDeOtroProducto() {
        Producto otro = Producto.builder().id(99).nombre("Concha").build();
        when(productoRepository.findById(99)).thenReturn(Optional.of(otro));
        when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));

        assertThrows(SolicitudInvalidaException.class, () -> service.crear(
                ProduccionRequest.builder().productoId(99).formulaId(2).cantidad(1).build()));
    }

    @Test
    @DisplayName("Un producto de reventa no admite ordenes de produccion")
    void reventaNoSeProduce() {
        Producto gaseosa = Producto.builder().id(70).nombre("Gaseosa")
                .tipo(ues.edu.sv.panaderia.config.TipoProducto.REVENTA).build();
        when(productoRepository.findById(70)).thenReturn(Optional.of(gaseosa));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class, () -> service.crear(
                ProduccionRequest.builder().productoId(70).formulaId(2).cantidad(1).build()));

        assertTrue(error.getMessage().contains("reventa"));
        verify(produccionRepository, never()).save(any());
    }

    @Test
    @DisplayName("No se elimina una orden terminada")
    void noEliminaTerminada() {
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("TERMINADO", 1)));

        assertThrows(ConflictoException.class, () -> service.eliminar(7));
        verify(produccionRepository, never()).delete(any());
    }

    @Test
    @DisplayName("La orden guarda la fecha planificada indicada")
    void guardaFechaPlanificada() throws Exception {
        LocalDate fecha = LocalDate.now().plusDays(3);
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
        when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));

        service.crear(ProduccionRequest.builder().productoId(1).formulaId(2).cantidad(1)
                .fechaPlanificada(fecha).build());

        ArgumentCaptor<Produccion> guardada = ArgumentCaptor.forClass(Produccion.class);
        verify(produccionRepository).save(guardada.capture());
        assertEquals(fecha, guardada.getValue().getFechaPlanificada());
    }

    @Test
    @DisplayName("La orden se registra en la sucursal del usuario si no se indica otra")
    void ordenEnSucursalDelUsuario() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
        when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));

        service.crear(ProduccionRequest.builder().productoId(1).formulaId(2).cantidad(1)
                .fechaPlanificada(LocalDate.now()).build(), 9);

        ArgumentCaptor<Produccion> guardada = ArgumentCaptor.forClass(Produccion.class);
        verify(produccionRepository).save(guardada.capture());
        assertEquals(norte, guardada.getValue().getSucursal());
    }

    @Test
    @DisplayName("Una sucursal pedida en la solicitud manda sobre la del usuario")
    void ordenEnSucursalIndicada() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
        when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));

        service.crear(ProduccionRequest.builder().productoId(1).formulaId(2).cantidad(1).sucursalId(1)
                .fechaPlanificada(LocalDate.now()).build(), 9);

        ArgumentCaptor<Produccion> guardada = ArgumentCaptor.forClass(Produccion.class);
        verify(produccionRepository).save(guardada.capture());
        assertEquals(principal, guardada.getValue().getSucursal());
    }

    @Test
    @DisplayName("Produce con los insumos de su sucursal: aunque Principal tenga harina, Norte no alcanza")
    void produccionUsaLaExistenciaDeSuSucursal() throws Exception {
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("PENDIENTE", 1, norte)));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.cambiarEstado(7, "TERMINADO"));

        assertTrue(error.getMessage().contains("Norte"), error.getMessage());
        assertTrue(error.getMessage().contains("Harina (faltan 2 kg)"), error.getMessage());
        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
    }

    @Test
    @DisplayName("La salida de insumos y la entrada del producto ocurren en la sucursal de la orden")
    void movimientosEnLaSucursalDeLaOrden() throws Exception {
        lenient().when(inventarioSucursalService.existenciaMateria(5, 2)).thenReturn(new BigDecimal("10"));
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("PRODUCION", 1, norte)));

        service.cambiarEstado(7, "TERMINADO");

        verify(inventarioSucursalService).materiaEn(harina, norte);
        verify(inventarioSucursalService).productoEn(producto, norte);
    }

    @Test
    @DisplayName("La descarga de insumos aplica la merma de la formula y redondea hacia arriba")
    void descargaAplicaMerma() throws Exception {
        formula.setPorcentajeMerma(new BigDecimal("10"));
        when(produccionRepository.findById(7)).thenReturn(Optional.of(orden("PRODUCION", 2)));

        service.cambiarEstado(7, "TERMINADO");

        ArgumentCaptor<MovimientoInventarioRequest> salida =
                ArgumentCaptor.forClass(MovimientoInventarioRequest.class);
        verify(movimientoInventarioService).crear(salida.capture());
        // 2 lotes x 2 kg x 1.10 de merma = 4.400 kg
        assertEquals(0, new BigDecimal("4.400").compareTo(salida.getValue().getCantidad()));
    }

    private Produccion orden(String estado, int lotes) {
        return orden(estado, lotes, principal);
    }

    private Produccion orden(String estado, int lotes, Sucursal sucursal) {
        return Produccion.builder().id(7).producto(producto).formula(formula).sucursal(sucursal)
                .cantidad(lotes).estado(estado).build();
    }
}
