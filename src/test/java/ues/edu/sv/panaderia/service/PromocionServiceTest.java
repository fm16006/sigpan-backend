package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.config.AlcancePromocion;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.ValidacionCamposException;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Promocion;
import ues.edu.sv.panaderia.modelo.entity.PromocionCategoria;
import ues.edu.sv.panaderia.modelo.entity.PromocionProducto;
import ues.edu.sv.panaderia.modelo.mapper.PromocionMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionCategoriaRepository;
import ues.edu.sv.panaderia.repository.PromocionProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** HU-64: validaciones del alcance, limpieza de relaciones y bitacora con valor anterior y posterior. */
@ExtendWith(MockitoExtension.class)
class PromocionServiceTest {

    @Mock
    private PromocionRepository promocionRepository;
    @Mock
    private PromocionProductoRepository promocionProductoRepository;
    @Mock
    private PromocionCategoriaRepository promocionCategoriaRepository;
    @Mock
    private ProductoRepository productoRepository;
    @Mock
    private CategoriaRepository categoriaRepository;
    @Mock
    private LogService logService;

    private PromocionService service;

    private final List<PromocionProducto> vinculos = new ArrayList<>();
    private final List<PromocionCategoria> vinculosCategoria = new ArrayList<>();
    private final List<Producto> productos = new ArrayList<>();
    private final List<Categoria> categorias = new ArrayList<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-10-10T15:00:00Z"), ZoneOffset.UTC);
        service = new PromocionService(promocionRepository, promocionProductoRepository,
                promocionCategoriaRepository, productoRepository, categoriaRepository, new PromocionMapper(),
                logService, new ObjectMapper().findAndRegisterModules(), reloj);

        lenient().when(promocionRepository.save(any())).thenAnswer(i -> {
            Promocion p = i.getArgument(0);
            if (p.getId() == null) {
                p.setId(50);
            }
            return p;
        });
        lenient().when(promocionProductoRepository.findByPromocionId(any())).thenAnswer(i -> List.copyOf(vinculos));
        lenient().when(promocionProductoRepository.findByPromocionIdIn(anyCollection()))
                .thenAnswer(i -> List.copyOf(vinculos));
        lenient().when(promocionCategoriaRepository.findByIdPromocionId(any()))
                .thenAnswer(i -> List.copyOf(vinculosCategoria));
        lenient().when(promocionCategoriaRepository.findByIdPromocionIdIn(anyCollection()))
                .thenAnswer(i -> List.copyOf(vinculosCategoria));
        lenient().when(promocionProductoRepository.save(any())).thenAnswer(i -> {
            vinculos.add(i.getArgument(0));
            return i.getArgument(0);
        });
        lenient().when(promocionCategoriaRepository.save(any())).thenAnswer(i -> {
            vinculosCategoria.add(i.getArgument(0));
            return i.getArgument(0);
        });
        lenient().doAnswer(i -> {
            ((Iterable<PromocionProducto>) i.getArgument(0)).forEach(vinculos::remove);
            return null;
        }).when(promocionProductoRepository).deleteAll(anyIterable());
        lenient().doAnswer(i -> {
            ((Iterable<PromocionCategoria>) i.getArgument(0)).forEach(vinculosCategoria::remove);
            return null;
        }).when(promocionCategoriaRepository).deleteAll(anyIterable());
        lenient().when(productoRepository.getReferenceById(any()))
                .thenAnswer(i -> productos.stream().filter(p -> p.getId().equals(i.getArgument(0))).findFirst()
                        .orElseThrow());
        lenient().when(productoRepository.findAllById(any())).thenAnswer(i -> {
            List<Integer> pedidos = new ArrayList<>();
            ((Iterable<Integer>) i.getArgument(0)).forEach(pedidos::add);
            return productos.stream().filter(p -> pedidos.contains(p.getId())).toList();
        });
        lenient().when(categoriaRepository.findAllById(any())).thenAnswer(i -> {
            List<Integer> pedidas = new ArrayList<>();
            ((Iterable<Integer>) i.getArgument(0)).forEach(pedidas::add);
            return categorias.stream().filter(c -> pedidas.contains(c.getId())).toList();
        });
    }

    private Producto producto(int id, String nombre, boolean activo) {
        Producto p = Producto.builder().id(id).nombre(nombre).activo(activo).build();
        productos.add(p);
        return p;
    }

    private void categoria(int id, String nombre, boolean activo) {
        categorias.add(Categoria.builder().id(id).nombre(nombre).activo(activo).build());
    }

    private PromocionRequest.PromocionRequestBuilder base(String alcance) {
        return PromocionRequest.builder().nombre("Temporada").tipoDescuento("PORCENTAJE")
                .valorDescuento(new BigDecimal("10")).fechaInicio(LocalDate.of(2026, 10, 1))
                .fechaFin(LocalDate.of(2026, 10, 31)).alcance(alcance);
    }

    private Promocion existente(AlcancePromocion alcance) {
        Promocion p = Promocion.builder().id(7).nombre("Vieja").tipo("PORCENTAJE").valor(BigDecimal.TEN)
                .fechaInicio(LocalDate.of(2026, 10, 1)).fechaFin(LocalDate.of(2026, 10, 31)).alcance(alcance).build();
        when(promocionRepository.findById(7)).thenReturn(Optional.of(p));
        return p;
    }

    private String errorDe(Executable accion) {
        ValidacionCamposException ex = assertThrows(ValidacionCamposException.class, accion);
        return ex.getErrores().keySet().iterator().next() + ": " + ex.getErrores().values().iterator().next();
    }

    @Test
    @DisplayName("PRODUCTOS sin productos se rechaza con el mensaje en el campo productoIds")
    void productosVacio() {
        String error = errorDe(() -> service.crear(base("PRODUCTOS").productoIds(List.of()).build()));

        assertTrue(error.startsWith("productoIds: Elegí al menos un producto activo"), error);
        verify(promocionRepository, never()).save(any());
    }

    @Test
    @DisplayName("PRODUCTOS con un producto desactivado nuevo se rechaza")
    void productoDesactivadoNuevo() {
        producto(1, "Pan", false);

        String error = errorDe(() -> service.crear(base("PRODUCTOS").productoIds(List.of(1)).build()));

        assertTrue(error.contains("desactivado"), error);
    }

    @Test
    @DisplayName("un producto ya vinculado que se desactivo se tolera, pero debe quedar al menos uno activo")
    void productoVinculadoDesactivado() throws Exception {
        Promocion vieja = existente(AlcancePromocion.PRODUCTOS);
        Producto pan = producto(1, "Pan", false);
        vinculos.add(PromocionProducto.builder().id(1).promocion(vieja).producto(pan).build());

        String sinActivo = errorDe(() -> service.actualizar(7, base("PRODUCTOS").productoIds(List.of(1)).build()));
        assertTrue(sinActivo.contains("al menos un producto activo"), sinActivo);

        producto(2, "Concha", true);
        PromocionResponse r = service.actualizar(7, base("PRODUCTOS").productoIds(List.of(1, 2)).build());
        assertEquals(List.of(1, 2), r.getProductoIds());
    }

    @Test
    @DisplayName("PRODUCTOS con un id inexistente se rechaza")
    void productoInexistente() {
        producto(1, "Pan", true);

        String error = errorDe(() -> service.crear(base("PRODUCTOS").productoIds(List.of(1, 99)).build()));

        assertEquals("productoIds: El producto 99 no existe.", error);
    }

    @Test
    @DisplayName("CATEGORIAS exige al menos una categoria y rechaza categorias desactivadas nuevas")
    void categoriasValidaciones() {
        categoria(1, "Postres", false);

        String vacio = errorDe(() -> service.crear(base("CATEGORIAS").categoriaIds(List.of()).build()));
        String inactiva = errorDe(() -> service.crear(base("CATEGORIAS").categoriaIds(List.of(1)).build()));

        assertTrue(vacio.startsWith("categoriaIds: Elegí al menos una categoría activa"), vacio);
        assertTrue(inactiva.contains("desactivada"), inactiva);
    }

    @Test
    @DisplayName("crear con CATEGORIAS guarda las categorias, ignora los productos y devuelve los nombres")
    void crearPorCategorias() throws Exception {
        categoria(1, "Postres", true);
        categoria(2, "Bebidas", true);

        PromocionResponse r = service.crear(
                base("CATEGORIAS").categoriaIds(List.of(1, 2)).productoIds(List.of(9)).build());

        assertEquals("CATEGORIAS", r.getAlcance());
        assertEquals(List.of(2, 1), r.getCategoriaIds());
        assertEquals(List.of("Bebidas", "Postres"), r.getCategorias());
        assertTrue(r.getProductoIds().isEmpty());
        assertTrue(vinculos.isEmpty());
        assertEquals(2, vinculosCategoria.size());
    }

    @Test
    @DisplayName("pasar a TODOS limpia productos y categorias vinculados")
    void todosLimpiaRelaciones() throws Exception {
        Promocion vieja = existente(AlcancePromocion.CATEGORIAS);
        vinculosCategoria.add(PromocionCategoria.de(7, 1));
        Producto pan = producto(1, "Pan", true);
        vinculos.add(PromocionProducto.builder().id(1).promocion(vieja).producto(pan).build());

        PromocionResponse r = service.actualizar(7,
                base("TODOS").categoriaIds(List.of(1)).productoIds(List.of(1)).build());

        assertEquals("TODOS", r.getAlcance());
        assertTrue(vinculos.isEmpty());
        assertTrue(vinculosCategoria.isEmpty());
        assertTrue(r.getProductoIds().isEmpty());
        assertTrue(r.getCategoriaIds().isEmpty());
    }

    @Test
    @DisplayName("sin alcance en el request (clientes anteriores) se conservan alcance y productos")
    void sinAlcanceConservaTodo() throws Exception {
        Promocion vieja = existente(AlcancePromocion.PRODUCTOS);
        Producto pan = producto(1, "Pan", true);
        vinculos.add(PromocionProducto.builder().id(1).promocion(vieja).producto(pan).build());

        PromocionResponse r = service.actualizar(7, base(null).nombre("Renombrada").build());

        assertEquals("PRODUCTOS", r.getAlcance());
        assertEquals(List.of(1), r.getProductoIds());
        assertEquals("Renombrada", r.getNombre());
        verify(promocionProductoRepository, never()).deleteAll(anyIterable());
    }

    @Test
    @DisplayName("la bitacora de una edicion guarda el alcance anterior y el posterior")
    void bitacoraConAnteriorYPosterior() throws Exception {
        Promocion vieja = existente(AlcancePromocion.PRODUCTOS);
        Producto pan = producto(1, "Pan", true);
        vinculos.add(PromocionProducto.builder().id(1).promocion(vieja).producto(pan).build());

        service.actualizar(7, base("TODOS").build());

        ArgumentCaptor<Object> anterior = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> posterior = ArgumentCaptor.forClass(Object.class);
        verify(logService).registrarCambio(eq(TipoEvento.ACTUALIZACION_INFORMACION.name()), anyString(),
                anterior.capture(), posterior.capture());
        Map<?, ?> antes = (Map<?, ?>) anterior.getValue();
        Map<?, ?> despues = (Map<?, ?>) posterior.getValue();
        assertEquals("PRODUCTOS", antes.get("alcance"));
        assertEquals(List.of(1), antes.get("productoIds"));
        assertEquals("TODOS", despues.get("alcance"));
        assertEquals(List.of(), despues.get("productoIds"));
    }

    @Test
    @DisplayName("crear registra en la bitacora el estado posterior con su alcance")
    void bitacoraDeCreacion() throws Exception {
        service.crear(base("TODOS").build());

        ArgumentCaptor<Object> posterior = ArgumentCaptor.forClass(Object.class);
        verify(logService).registrarCambio(eq(TipoEvento.REGISTRO_INFORMACION.name()), anyString(),
                eq(null), posterior.capture());
        assertEquals("TODOS", ((Map<?, ?>) posterior.getValue()).get("alcance"));
    }

    @Test
    @DisplayName("con muchos productos la bitacora guarda solo el total para no desbordar la columna")
    void bitacoraRecortaListasLargas() throws Exception {
        List<Integer> ids = new ArrayList<>();
        for (int i = 1000; i < 1400; i++) {
            producto(i, "Producto " + i, true);
            ids.add(i);
        }

        service.crear(base("PRODUCTOS").productoIds(ids).build());

        ArgumentCaptor<Object> posterior = ArgumentCaptor.forClass(Object.class);
        verify(logService).registrarCambio(eq(TipoEvento.REGISTRO_INFORMACION.name()), anyString(),
                eq(null), posterior.capture());
        Map<?, ?> datos = (Map<?, ?>) posterior.getValue();
        assertEquals(400, datos.get("totalProductos"));
        assertTrue(!datos.containsKey("productoIds"));
        assertTrue(new ObjectMapper().writeValueAsString(datos).length() < 1000);
    }
}
