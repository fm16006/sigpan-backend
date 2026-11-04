package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.config.RelojConfig;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Liquidacion;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.EmpresaRepository;
import ues.edu.sv.panaderia.repository.EscalaPrecioRepository;
import ues.edu.sv.panaderia.repository.LiquidacionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionCategoriaRepository;
import ues.edu.sv.panaderia.repository.PromocionProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** HU-32: la cotizacion consulta la base en lote, sin importar cuantas lineas tenga la canasta. */
@ExtendWith(MockitoExtension.class)
class CotizacionEnLoteTest {

    @Mock private ProductoRepository productoRepository;
    @Mock private PromocionRepository promocionRepository;
    @Mock private PromocionProductoRepository promocionProductoRepository;
    @Mock private PromocionCategoriaRepository promocionCategoriaRepository;
    @Mock private ComboRepository comboRepository;
    @Mock private ComboDetalleRepository comboDetalleRepository;
    @Mock private EscalaPrecioRepository escalaPrecioRepository;
    @Mock private LiquidacionRepository liquidacionRepository;
    @Mock private InventarioSucursalService inventarioSucursalService;
    @Mock private EmpresaRepository empresaRepository;

    private MotorPromocionesService motor;

    @BeforeEach
    void preparar() {
        // 15:00 UTC = 09:00 en El Salvador.
        Clock reloj = Clock.fixed(Instant.parse("2026-10-10T15:00:00Z"), RelojConfig.ZONA_ESTABLECIMIENTO);
        motor = new MotorPromocionesService(productoRepository, promocionRepository, promocionProductoRepository,
                promocionCategoriaRepository, comboRepository, comboDetalleRepository, escalaPrecioRepository,
                liquidacionRepository, inventarioSucursalService, reloj);
    }

    private static Producto producto(int id) {
        return Producto.builder().id(id).nombre("Pan " + id).precio(new BigDecimal("0.50")).activo(true)
                .categoria(Categoria.builder().id(1).nombre("Pan dulce").build()).build();
    }

    private static List<LineaVentaRequest> canasta(int lineas) {
        return IntStream.rangeClosed(1, lineas)
                .mapToObj(id -> LineaVentaRequest.builder().productoId(id).cantidad(2).build())
                .toList();
    }

    @Test
    @DisplayName("HU-32: 20 lineas se cargan con una sola consulta de productos, no una por linea")
    void productosEnUnaConsulta() {
        when(productoRepository.findAllById(any())).thenReturn(IntStream.rangeClosed(1, 20)
                .mapToObj(CotizacionEnLoteTest::producto).toList());

        CotizacionResponse cotizacion = motor.cotizar(canasta(20));

        assertEquals(20, cotizacion.getLineas().size());
        assertEquals(0, new BigDecimal("20.00").compareTo(cotizacion.getTotal()));
        verify(productoRepository, times(1)).findAllById(any());
        verify(productoRepository, never()).findById(anyInt());
    }

    @Test
    @DisplayName("Un producto que no existe sigue respondiendo 'no existe' con su id")
    void productoInexistente() {
        when(productoRepository.findAllById(any())).thenReturn(List.of(producto(1)));

        RecursoNoEncontradoException error = assertThrows(RecursoNoEncontradoException.class,
                () -> motor.cotizar(canasta(2)));

        assertEquals("El producto 2 no existe.", error.getMessage());
    }

    @Test
    @DisplayName("HU-28: las existencias de todas las liquidaciones salen de una sola consulta")
    void liquidacionesEnUnaConsulta() {
        Producto pan = producto(1);
        Producto concha = producto(2);
        when(liquidacionRepository.findByActivoTrue()).thenReturn(List.of(
                liquidacion(7, pan, 5), liquidacion(8, concha, 5)));
        when(inventarioSucursalService.existenciasProductos())
                .thenReturn(Map.of(1, new BigDecimal("9"), 2, new BigDecimal("3")));

        MotorPromocionesService.Reglas reglas = motor.reglasVigentes();

        // Al pan le sobran 4 sobre el umbral; la concha no llega al umbral y no se liquida.
        assertEquals(1, reglas.liquidaciones().size());
        assertEquals(4, reglas.liquidaciones().get(0).unidades());
        verify(inventarioSucursalService, times(1)).existenciasProductos();
        verify(inventarioSucursalService, never()).existenciaProducto(anyInt());
    }

    @Test
    @DisplayName("Sin liquidaciones activas ni se consultan las existencias")
    void sinLiquidacionesNoConsultaExistencias() {
        motor.reglasVigentes();

        verify(inventarioSucursalService, never()).existenciasProductos();
    }

    @Test
    @DisplayName("HU-32: cotizar con sugerencias carga las reglas vigentes una sola vez")
    void reglasUnaSolaVez() {
        when(productoRepository.findAllById(any())).thenReturn(IntStream.rangeClosed(1, 20)
                .mapToObj(CotizacionEnLoteTest::producto).toList());
        ConsultasVentaService consultas = new ConsultasVentaService(null, null, null, productoRepository,
                comboRepository, null, motor, new CalculadoraIva(empresaRepository), inventarioSucursalService,
                null, null, null, null, null);

        CotizacionResponse cotizacion = consultas.cotizarConSugerencias(canasta(20));

        assertEquals(0, new BigDecimal("20.00").compareTo(cotizacion.getTotal()));
        verify(promocionRepository, times(1)).findByActivoTrue();
        verify(comboRepository, times(1)).findByActivoTrue();
        verify(escalaPrecioRepository, times(1)).findByActivoTrue();
        verify(liquidacionRepository, times(1)).findByActivoTrue();
    }

    private static Liquidacion liquidacion(int id, Producto producto, int umbral) {
        return Liquidacion.builder().id(id).producto(producto).porcentaje(new BigDecimal("30")).umbral(umbral)
                .horaInicio(LocalTime.of(6, 0)).horaFin(LocalTime.of(20, 0)).activo(true).build();
    }
}
