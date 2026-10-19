package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.ComboRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboPosResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ComboResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.mapper.ComboMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComboServiceTest {

    private static final Sucursal NORTE = Sucursal.builder().id(2).nombre("Norte").codigo("NOR").build();

    @Mock
    private ComboRepository comboRepository;

    @Mock
    private ComboDetalleRepository comboDetalleRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private InventarioSucursalService inventarioSucursalService;

    @Mock
    private LogService logService;

    private ComboService service;
    private Producto pan;
    private Producto cafe;

    @BeforeEach
    void preparar() {
        service = new ComboService(comboRepository, new ComboMapper(), logService, new ObjectMapper(),
                comboDetalleRepository, categoriaRepository, inventarioSucursalService);
        lenient().when(comboRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(inventarioSucursalService.sucursalDe(2, 7)).thenReturn(NORTE);
        pan = Producto.builder().id(10).nombre("Pan frances").precio(new BigDecimal("0.50")).build();
        cafe = Producto.builder().id(11).nombre("Cafe").precio(new BigDecimal("1.50")).build();
    }

    private ComboRequest solicitud(Integer categoriaId) {
        return ComboRequest.builder().nombre("Desayuno").precio(new BigDecimal("1.50")).categoriaId(categoriaId).build();
    }

    private Combo combo(int id, String nombre, Categoria categoria) {
        return Combo.builder().id(id).nombre(nombre).precio(new BigDecimal("1.50")).categoria(categoria).build();
    }

    private ComboDetalle linea(Combo combo, Producto producto, int cantidad) {
        return ComboDetalle.builder().combo(combo).producto(producto).cantidad(cantidad).build();
    }

    // ---- categoria del combo

    @Test
    @DisplayName("crear un combo con una categoria activa la guarda y la devuelve")
    void crearConCategoriaValida() throws Exception {
        Categoria promociones = Categoria.builder().id(5).nombre("Promociones").build();
        when(categoriaRepository.findById(5)).thenReturn(Optional.of(promociones));

        ComboResponse respuesta = service.crear(solicitud(5));

        assertEquals(5, respuesta.getCategoriaId());
        assertEquals("Promociones", respuesta.getCategoria());
    }

    @Test
    @DisplayName("la categoria del combo es opcional")
    void crearSinCategoria() throws Exception {
        ComboResponse respuesta = service.crear(solicitud(null));

        assertNull(respuesta.getCategoriaId());
        assertNull(respuesta.getCategoria());
        verify(categoriaRepository, never()).findById(any());
    }

    @Test
    @DisplayName("una categoria inexistente responde 404 y no guarda el combo")
    void crearConCategoriaInexistente() {
        when(categoriaRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.crear(solicitud(99)));
        verify(comboRepository, never()).save(any());
    }

    @Test
    @DisplayName("una categoria desactivada no se puede asignar a un combo")
    void crearConCategoriaInactiva() {
        when(categoriaRepository.findById(5))
                .thenReturn(Optional.of(Categoria.builder().id(5).nombre("Vieja").activo(false).build()));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.crear(solicitud(5)));

        assertEquals("La categoría 'Vieja' está desactivada", error.getMessage());
        verify(comboRepository, never()).save(any());
    }

    @Test
    @DisplayName("al editar, el combo conserva su categoria aunque se haya desactivado; no admite cambiar a otra inactiva")
    void actualizarConCategoriaInactiva() throws Exception {
        Categoria vieja = Categoria.builder().id(5).nombre("Vieja").activo(false).build();
        Categoria otraInactiva = Categoria.builder().id(6).nombre("Otra").activo(false).build();
        Combo existente = combo(1, "Desayuno", vieja);
        when(comboRepository.findById(1)).thenReturn(Optional.of(existente));
        when(categoriaRepository.findById(5)).thenReturn(Optional.of(vieja));
        when(categoriaRepository.findById(6)).thenReturn(Optional.of(otraInactiva));

        assertEquals(5, service.actualizar(1, solicitud(5)).getCategoriaId());
        assertThrows(SolicitudInvalidaException.class, () -> service.actualizar(1, solicitud(6)));
    }

    @Test
    @DisplayName("actualizar permite quitar la categoria")
    void actualizarQuitaCategoria() throws Exception {
        Combo existente = combo(1, "Desayuno", Categoria.builder().id(5).nombre("Promociones").build());
        when(comboRepository.findById(1)).thenReturn(Optional.of(existente));

        assertNull(service.actualizar(1, solicitud(null)).getCategoriaId());
    }

    // ---- combos del punto de venta

    @Test
    @DisplayName("el POS calcula cuantos combos alcanzan con la existencia de la sucursal (minimo entre lineas)")
    void disponibilidadPorSucursal() {
        Combo desayuno = combo(1, "Desayuno", Categoria.builder().id(5).nombre("Promociones").build());
        when(comboRepository.findByActivoTrue()).thenReturn(List.of(desayuno));
        when(comboDetalleRepository.findByComboActivoTrue())
                .thenReturn(List.of(linea(desayuno, pan, 2), linea(desayuno, cafe, 1)));
        // 7 panes / 2 = 3; 5 cafes / 1 = 5 -> alcanzan 3
        when(inventarioSucursalService.existenciasProductos(2))
                .thenReturn(Map.of(10, new BigDecimal("7"), 11, new BigDecimal("5")));

        List<ComboPosResponse> combos = service.listarParaPos(2, 7);

        assertEquals(1, combos.size());
        ComboPosResponse respuesta = combos.get(0);
        assertEquals(3, respuesta.getDisponible());
        assertEquals(2, respuesta.getSucursalId());
        assertEquals("Promociones", respuesta.getCategoria());
        assertEquals(2, respuesta.getLineas().size());
        assertEquals(10, respuesta.getLineas().get(0).getProductoId());
        assertEquals(2, respuesta.getLineas().get(0).getCantidad());
    }

    @Test
    @DisplayName("un producto sin existencia en la sucursal deja el combo en cero")
    void sinExistenciaEsCero() {
        Combo desayuno = combo(1, "Desayuno", null);
        when(comboRepository.findByActivoTrue()).thenReturn(List.of(desayuno));
        when(comboDetalleRepository.findByComboActivoTrue())
                .thenReturn(List.of(linea(desayuno, pan, 1), linea(desayuno, cafe, 1)));
        when(inventarioSucursalService.existenciasProductos(2)).thenReturn(Map.of(10, new BigDecimal("40")));

        List<ComboPosResponse> combos = service.listarParaPos(2, 7);

        assertEquals(0, combos.get(0).getDisponible());
        assertNull(combos.get(0).getCategoriaId());
    }

    @Test
    @DisplayName("excluye los combos con un producto inactivo o no habilitado en el POS, y los que no tienen lineas")
    void excluyeCombosNoVendibles() {
        Combo bueno = combo(1, "Bueno", null);
        Combo sinPos = combo(2, "Sin POS", null);
        Combo inactivo = combo(3, "Inactivo", null);
        Combo vacio = combo(4, "Vacio", null);
        Producto soloTienda = Producto.builder().id(12).nombre("Pastel").disponiblePos(false).build();
        Producto descontinuado = Producto.builder().id(13).nombre("Viejo").activo(false).build();
        when(comboRepository.findByActivoTrue()).thenReturn(List.of(bueno, sinPos, inactivo, vacio));
        when(comboDetalleRepository.findByComboActivoTrue()).thenReturn(List.of(
                linea(bueno, pan, 1),
                linea(sinPos, pan, 1), linea(sinPos, soloTienda, 1),
                linea(inactivo, descontinuado, 1)));
        when(inventarioSucursalService.existenciasProductos(2)).thenReturn(Map.of(10, new BigDecimal("4")));

        List<ComboPosResponse> combos = service.listarParaPos(2, 7);

        assertEquals(List.of("Bueno"), combos.stream().map(ComboPosResponse::getNombre).toList());
        assertEquals(4, combos.get(0).getDisponible());
    }

    @Test
    @DisplayName("la existencia fraccionaria se redondea hacia abajo y la negativa cuenta como cero")
    void redondeoDeExistencia() {
        assertEquals(2, ComboService.alcanzan(new BigDecimal("5.9"), 2));
        assertEquals(0, ComboService.alcanzan(new BigDecimal("1.9"), 2));
        assertEquals(0, ComboService.alcanzan(new BigDecimal("-3"), 1));
        assertEquals(0, ComboService.alcanzan(null, 1));
    }

    @Test
    @DisplayName("ordena los combos por nombre")
    void ordenaPorNombre() {
        Combo b = combo(1, "Brunch", null);
        Combo a = combo(2, "Almuerzo", null);
        when(comboRepository.findByActivoTrue()).thenReturn(List.of(b, a));
        when(comboDetalleRepository.findByComboActivoTrue()).thenReturn(List.of(linea(b, pan, 1), linea(a, pan, 1)));
        when(inventarioSucursalService.existenciasProductos(2)).thenReturn(Map.of(10, BigDecimal.TEN));

        assertEquals(List.of("Almuerzo", "Brunch"),
                service.listarParaPos(2, 7).stream().map(ComboPosResponse::getNombre).toList());
    }
}
