package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.ProductoMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.ProduccionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    private static final Sucursal PRINCIPAL = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();

    private ProductoService service;
    private Categoria categoria;

    @BeforeEach
    void preparar() {
        service = new ProductoService(
                productoRepository,
                categoriaRepository,
                new ProductoMapper(),
                logService,
                new ObjectMapper().findAndRegisterModules(),
                formulaRepository,
                produccionRepository,
                movimientoInventarioService,
                inventarioSucursalService
        );
        categoria = Categoria.builder().id(1).nombre("Pan").build();
        lenient().when(productoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(inventarioSucursalService.sucursalEnLinea()).thenReturn(PRINCIPAL);
        lenient().when(movimientoInventarioService.costoVigenteProductoEn(any(), any()))
                .thenReturn(BigDecimal.ZERO);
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
        when(movimientoInventarioService.costoVigenteProductoEn(8, 1)).thenReturn(new BigDecimal("0.6250"));

        ProductoResponse respuesta = service.buscarPorId(8);

        assertEquals(new BigDecimal("0.6250"), respuesta.getCostoPromedio());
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
    @DisplayName("El catalogo muestra por defecto la existencia de la sucursal de la tienda en linea")
    void catalogoUsaLaSucursalEnLinea() {
        Producto pan = Producto.builder().id(1).nombre("Pan").categoria(categoria).precio(BigDecimal.ONE).build();
        Producto concha = Producto.builder().id(2).nombre("Concha").categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findAll()).thenReturn(java.util.List.of(pan, concha));
        when(inventarioSucursalService.existenciasProductos(1))
                .thenReturn(java.util.Map.of(1, new BigDecimal("12")));

        var respuestas = service.listar();

        assertEquals(12, respuestas.get(0).getDisponible());
        assertEquals(false, respuestas.get(0).getAgotado());
        assertEquals(1, respuestas.get(0).getSucursalId());
        assertEquals(0, respuestas.get(1).getDisponible());
        assertEquals(true, respuestas.get(1).getAgotado());
    }

    @Test
    @DisplayName("Con sucursalId la disponibilidad es la de esa sucursal y con null la suma de todas")
    void disponibilidadPorSucursalOTotal() {
        Producto pan = Producto.builder().id(1).nombre("Pan").categoria(categoria).precio(BigDecimal.ONE).build();
        when(productoRepository.findById(1)).thenReturn(Optional.of(pan));
        when(inventarioSucursalService.existenciasProductos(2))
                .thenReturn(java.util.Map.of(1, BigDecimal.ZERO));
        when(inventarioSucursalService.existenciasProductos(null))
                .thenReturn(java.util.Map.of(1, new BigDecimal("30")));

        ProductoResponse enNorte = service.buscarPorId(1, 2);
        ProductoResponse total = service.buscarPorId(1, null);

        assertEquals(true, enNorte.getAgotado());
        assertEquals(2, enNorte.getSucursalId());
        assertEquals(30, total.getDisponible());
        assertNull(total.getSucursalId());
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
