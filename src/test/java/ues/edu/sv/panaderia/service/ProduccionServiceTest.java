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
import ues.edu.sv.panaderia.excepcion.InsumosInsuficientesException;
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

    @Mock
    private FormulaVersionService versionService;

    private ProduccionService service;

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();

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
                inventarioSucursalService,
                versionService
        );

        producto = Producto.builder().id(1).nombre("Pan frances")
                .categoria(Categoria.builder().id(1).nombre("Pan").build()).build();

        harina = MateriaPrima.builder().id(5).nombre("Harina").unidadMedida("kg").build();
        // Hay 10 kg de harina.
        lenient().when(inventarioSucursalService.existenciaMateria(5)).thenReturn(new BigDecimal("10"));
        lenient().when(inventarioSucursalService.materiaEn(any())).thenAnswer(i ->
                InventarioMateriaPrima.builder().id(50).materiaPrima(i.getArgument(0)).sucursal(principal).build());
        lenient().when(inventarioSucursalService.productoEn(any())).thenAnswer(i ->
                InventarioProducto.builder().id(30).producto(i.getArgument(0)).sucursal(principal).build());
        lenient().when(inventarioSucursalService.principal()).thenReturn(principal);

        formula = Formula.builder().id(2).nombre("Pan frances base").producto(producto)
                .cantidadProduccion(new BigDecimal("20")).build();
        formula.getDetalles().add(FormulaDetalle.builder().formula(formula)
                .materiaPrima(harina).cantidad(new BigDecimal("2")).build());

        lenient().when(produccionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        // Sin version guardada la orden usa la formula actual.
        lenient().when(versionService.formulaConfirmada(any())).thenAnswer(i ->
                ((Produccion) i.getArgument(0)).getFormula());
    }

    @Test
    @DisplayName("Pasar a PRODUCION no mueve inventario")
    void enProduccionNoMueveInventario() throws Exception {
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("PENDIENTE", 1)));

        service.cambiarEstado(7, "PRODUCION");

        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("Pasar a TERMINADO descarga insumos y da entrada al producto una sola vez")
    void terminarMueveInventario() throws Exception {
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("PRODUCION", 2)));

        service.cambiarEstado(7, "TERMINADO");

        verify(movimientoInventarioService, times(1)).crear(any(MovimientoInventarioRequest.class));
        verify(movimientoInventarioService, times(1)).crear(any(MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("Una orden terminada o cancelada no cambia de estado")
    void estadosFinales() {
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("TERMINADO", 1)));

        assertThrows(ConflictoException.class, () -> service.cambiarEstado(7, "CANCELADO"));
    }

    @Test
    @DisplayName("Cancelar no mueve inventario")
    void cancelarNoMueveInventario() throws Exception {
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("PENDIENTE", 1)));

        service.cambiarEstado(7, "CANCELADO");

        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
    }

    @Test
    @DisplayName("Un estado inexistente se rechaza")
    void estadoInvalido() {
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("PENDIENTE", 1)));

        assertThrows(SolicitudInvalidaException.class, () -> service.cambiarEstado(7, "LISTO"));
    }

    @Test
    @DisplayName("Si un insumo no alcanza se indica cual y cuanto falta, sin mover inventario")
    void insumoInsuficiente() throws Exception {
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("PENDIENTE", 6)));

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
    @DisplayName("HU-22: si faltan insumos al planificar avisa cuanto falta; confirmando deja constancia")
    void planificarConFaltante() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
        when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));
        when(versionService.registrar(formula)).thenReturn(3);
        ProduccionRequest pedido = ProduccionRequest.builder().productoId(1).formulaId(2).cantidad(6)
                .fechaPlanificada(LocalDate.now()).build();

        InsumosInsuficientesException error = assertThrows(InsumosInsuficientesException.class,
                () -> service.crear(pedido));
        assertEquals(0, new BigDecimal("2").compareTo(error.getFaltantes().get(0).falta()));
        verify(produccionRepository, never()).save(any());

        pedido.setConfirmarConFaltante(true);
        service.crear(pedido);

        ArgumentCaptor<Produccion> guardada = ArgumentCaptor.forClass(Produccion.class);
        verify(produccionRepository).save(guardada.capture());
        assertEquals("Harina (faltan 2 kg)", guardada.getValue().getFaltantes());
        assertEquals(3, guardada.getValue().getFormulaVersion());
    }

    @Test
    @DisplayName("HU-21: lo obtenido entra al inventario y la diferencia queda como merma de proceso")
    void cantidadObtenida() throws Exception {
        Produccion orden = orden("PRODUCION", 2);
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden));

        service.cambiarEstado(7, "TERMINADO", new BigDecimal("35"));

        // Entra lo planificado (2 lotes x 20) y sale la diferencia como merma de proceso: el kardex la muestra.
        ArgumentCaptor<MovimientoProductoRequest> producto = ArgumentCaptor.forClass(MovimientoProductoRequest.class);
        verify(movimientoInventarioService, times(2)).crear(producto.capture());
        MovimientoProductoRequest entrada = producto.getAllValues().get(0);
        MovimientoProductoRequest merma = producto.getAllValues().get(1);
        assertEquals("ENTRADA", entrada.getTipo());
        assertEquals(MovimientoInventarioService.PRODUCCION, entrada.getClase());
        assertEquals(0, new BigDecimal("40").compareTo(entrada.getCantidad()));
        assertEquals("SALIDA", merma.getTipo());
        assertEquals(MovimientoInventarioService.MERMA_PROCESO, merma.getClase());
        assertEquals(0, new BigDecimal("5").compareTo(merma.getCantidad()));
        // Salio algo: la merma no saca valor, lo absorben las 35 que quedaron.
        assertEquals(0, BigDecimal.ZERO.compareTo(merma.getCostoInicial()));
        assertEquals(0, new BigDecimal("5").compareTo(orden.getMermaProceso()));
        assertEquals(0, new BigDecimal("35").compareTo(orden.getCantidadObtenida()));
    }

    @Test
    @DisplayName("HU-21: si sale de mas entra lo obtenido, sin merma, con el costo repartido")
    void salioDeMas() throws Exception {
        Produccion orden = orden("PRODUCION", 2);
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden));

        service.cambiarEstado(7, "TERMINADO", new BigDecimal("50"));

        ArgumentCaptor<MovimientoProductoRequest> entrada = ArgumentCaptor.forClass(MovimientoProductoRequest.class);
        verify(movimientoInventarioService).crear(entrada.capture());
        assertEquals(0, new BigDecimal("50").compareTo(entrada.getValue().getCantidad()));
        assertEquals(MovimientoInventarioService.PRODUCCION, entrada.getValue().getClase());
        assertEquals(0, new BigDecimal("-10").compareTo(orden.getMermaProceso()));
    }

    @Test
    @DisplayName("HU-21: lo obtenido no puede pasar del doble de lo planificado y la orden no cambia")
    void obtenidaConTope() throws Exception {
        Produccion orden = orden("PRODUCION", 5);
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden));

        // 5 lotes x 20 = 100 planificadas: 1 000 000 es un error de captura (antes dejaba existencia 1 000 168).
        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.cambiarEstado(7, "TERMINADO", new BigDecimal("1000000")));
        assertEquals("La cantidad obtenida (1000000) no puede pasar del doble de lo planificado (100): máximo 200.",
                error.getMessage());
        assertEquals("PRODUCION", orden.getEstado());
        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
        verify(movimientoInventarioService, never()).crear(any(MovimientoProductoRequest.class));
        verify(produccionRepository, never()).save(any());

        // El tope es inclusivo: 200 (el doble) sigue siendo valido.
        service.cambiarEstado(7, "TERMINADO", new BigDecimal("200"));
        assertEquals("TERMINADO", orden.getEstado());
        assertEquals(0, new BigDecimal("-100").compareTo(orden.getMermaProceso()));
    }

    @Test
    @DisplayName("HU-21: las salidas de insumos de la orden llevan la clase PRODUCCION")
    void salidasDeInsumosConClase() throws Exception {
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("PRODUCION", 2)));

        service.cambiarEstado(7, "TERMINADO");

        ArgumentCaptor<MovimientoInventarioRequest> salida =
                ArgumentCaptor.forClass(MovimientoInventarioRequest.class);
        verify(movimientoInventarioService).crear(salida.capture());
        assertEquals(MovimientoInventarioService.PRODUCCION, salida.getValue().getClase());
    }

    @Test
    @DisplayName("DEF-23: al terminar se descarga la version con que se confirmo, no la formula de hoy")
    void descargaLaVersionConfirmada() throws Exception {
        Produccion orden = orden("PRODUCION", 2);
        orden.setFormulaVersion(2);
        // La version 2 llevaba 1.5 kg de harina por lote; hoy la formula lleva 2 kg.
        Formula version2 = Formula.builder().id(2).nombre("Pan frances base").producto(producto)
                .cantidadProduccion(new BigDecimal("20")).build();
        version2.getDetalles().add(FormulaDetalle.builder().formula(version2)
                .materiaPrima(harina).cantidad(new BigDecimal("1.5")).build());
        when(versionService.formulaConfirmada(orden)).thenReturn(version2);
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden));

        service.cambiarEstado(7, "TERMINADO");

        ArgumentCaptor<MovimientoInventarioRequest> salida =
                ArgumentCaptor.forClass(MovimientoInventarioRequest.class);
        verify(movimientoInventarioService).crear(salida.capture());
        assertEquals(0, new BigDecimal("3").compareTo(salida.getValue().getCantidad()));
        assertEquals(0, new BigDecimal("3").compareTo(orden.getDetalles().get(0).getCantidad()));
    }

    @Test
    @DisplayName("La orden queda en la sucursal principal")
    void ordenEnLaPrincipal() throws Exception {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto));
        when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));

        service.crear(ProduccionRequest.builder().productoId(1).formulaId(2).cantidad(1)
                .fechaPlanificada(LocalDate.now()).build());

        ArgumentCaptor<Produccion> guardada = ArgumentCaptor.forClass(Produccion.class);
        verify(produccionRepository).save(guardada.capture());
        assertEquals(principal, guardada.getValue().getSucursal());
    }

    @Test
    @DisplayName("Sin insumos suficientes la orden no termina y no mueve inventario")
    void insumosInsuficientes() throws Exception {
        when(inventarioSucursalService.existenciaMateria(5)).thenReturn(BigDecimal.ONE);
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("PENDIENTE", 1)));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.cambiarEstado(7, "TERMINADO"));

        assertTrue(error.getMessage().startsWith("Insumos insuficientes: "), error.getMessage());
        assertTrue(error.getMessage().contains("Harina (faltan 1 kg)"), error.getMessage());
        verify(movimientoInventarioService, never()).crear(any(MovimientoInventarioRequest.class));
    }

    @Test
    @DisplayName("La descarga de insumos aplica la merma de la formula y redondea hacia arriba")
    void descargaAplicaMerma() throws Exception {
        formula.setPorcentajeMerma(new BigDecimal("10"));
        when(produccionRepository.buscarParaActualizar(7)).thenReturn(Optional.of(orden("PRODUCION", 2)));

        service.cambiarEstado(7, "TERMINADO");

        ArgumentCaptor<MovimientoInventarioRequest> salida =
                ArgumentCaptor.forClass(MovimientoInventarioRequest.class);
        verify(movimientoInventarioService).crear(salida.capture());
        // 2 lotes x 2 kg x 1.10 de merma = 4.400 kg
        assertEquals(0, new BigDecimal("4.400").compareTo(salida.getValue().getCantidad()));
    }

    private Produccion orden(String estado, int lotes) {
        return Produccion.builder().id(7).producto(producto).formula(formula).sucursal(principal)
                .cantidad(lotes).estado(estado).build();
    }
}
