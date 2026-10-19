package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.request.CategoriaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CategoriaResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.mapper.CategoriaMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoriaServiceTest {

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ComboRepository comboRepository;

    @Mock
    private LogService logService;

    private CategoriaService service;

    @BeforeEach
    void preparar() {
        service = new CategoriaService(categoriaRepository, productoRepository, comboRepository,
                new CategoriaMapper(), logService, new ObjectMapper());
        lenient().when(categoriaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(productoRepository.contarPorCategoria()).thenReturn(List.of());
        lenient().when(comboRepository.contarPorCategoria()).thenReturn(List.of());
    }

    private Categoria categoria(int id, String nombre, boolean activo) {
        return Categoria.builder().id(id).nombre(nombre).activo(activo).build();
    }

    private CategoriaRequest solicitud(String nombre, String descripcion) {
        return CategoriaRequest.builder().nombre(nombre).descripcion(descripcion).build();
    }

    @Test
    @DisplayName("crear recorta el nombre, deja la categoria activa y guarda la descripcion")
    void crear() throws Exception {
        when(categoriaRepository.existsByNombreIgnoreCase("Promociones")).thenReturn(false);

        CategoriaResponse respuesta = service.crear(solicitud("  Promociones ", " Combos del mes "));

        ArgumentCaptor<Categoria> guardada = ArgumentCaptor.forClass(Categoria.class);
        verify(categoriaRepository).save(guardada.capture());
        assertEquals("Promociones", guardada.getValue().getNombre());
        assertEquals("Combos del mes", guardada.getValue().getDescripcion());
        assertTrue(respuesta.getActivo());
    }

    @Test
    @DisplayName("el nombre debe ser unico sin distinguir mayusculas al crear")
    void nombreDuplicadoAlCrear() {
        when(categoriaRepository.existsByNombreIgnoreCase("pan")).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> service.crear(solicitud("pan", null)));

        assertEquals("Ya existe una categoría con el nombre pan", error.getMessage());
        verify(categoriaRepository, never()).save(any());
    }

    @Test
    @DisplayName("al actualizar se compara contra las demas categorias, no contra si misma")
    void nombreDuplicadoAlActualizar() {
        when(categoriaRepository.findById(2)).thenReturn(Optional.of(categoria(2, "Bebidas", true)));
        when(categoriaRepository.existsByNombreIgnoreCaseAndIdNot("Pan", 2)).thenReturn(true);

        assertThrows(ConflictoException.class, () -> service.actualizar(2, solicitud("Pan", null)));
        verify(categoriaRepository, never()).save(any());
    }

    @Test
    @DisplayName("actualizar guarda el valor anterior y el posterior en la bitacora")
    void actualizarRegistraCambio() throws Exception {
        when(categoriaRepository.findById(2)).thenReturn(Optional.of(categoria(2, "Bebidas", true)));
        when(categoriaRepository.existsByNombreIgnoreCaseAndIdNot("Bebidas frias", 2)).thenReturn(false);

        service.actualizar(2, solicitud("Bebidas frias", "Del refrigerador"));

        ArgumentCaptor<CategoriaResponse> anterior = ArgumentCaptor.forClass(CategoriaResponse.class);
        ArgumentCaptor<CategoriaResponse> posterior = ArgumentCaptor.forClass(CategoriaResponse.class);
        verify(logService).registrarCambio(anyString(), anyString(), anterior.capture(), posterior.capture());
        assertEquals("Bebidas", anterior.getValue().getNombre());
        assertEquals("Bebidas frias", posterior.getValue().getNombre());
    }

    @Test
    @DisplayName("eliminar desactiva la categoria en vez de borrarla")
    void desactivarNoBorra() throws Exception {
        Categoria pan = categoria(1, "Pan", true);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(pan));

        CategoriaResponse respuesta = service.desactivar(1);

        assertFalse(pan.getActivo());
        assertFalse(respuesta.getActivo());
        verify(categoriaRepository, never()).delete(any());
        verify(categoriaRepository, never()).deleteById(any());
        ArgumentCaptor<CategoriaResponse> anterior = ArgumentCaptor.forClass(CategoriaResponse.class);
        ArgumentCaptor<CategoriaResponse> posterior = ArgumentCaptor.forClass(CategoriaResponse.class);
        verify(logService).registrarCambio(eq("ELIMINAR_INFORMACION"), anyString(), anterior.capture(), posterior.capture());
        assertTrue(anterior.getValue().getActivo());
        assertFalse(posterior.getValue().getActivo());
    }

    @Test
    @DisplayName("desactivar una categoria ya inactiva no repite la bitacora")
    void desactivarEsIdempotente() throws Exception {
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(categoria(1, "Pan", false)));

        service.desactivar(1);

        verify(categoriaRepository, never()).save(any());
        verify(logService, never()).registrarCambio(anyString(), anyString(), any(), any());
    }

    @Test
    @DisplayName("reactivar vuelve a activar la categoria y lo registra")
    void reactivar() throws Exception {
        Categoria pan = categoria(1, "Pan", false);
        when(categoriaRepository.findById(1)).thenReturn(Optional.of(pan));

        CategoriaResponse respuesta = service.activar(1);

        assertTrue(pan.getActivo());
        assertTrue(respuesta.getActivo());
        verify(logService).registrarCambio(eq("ACTUALIZACION_INFORMACION"), anyString(), any(), any());
    }

    @Test
    @DisplayName("desactivar una categoria inexistente responde 404")
    void desactivarInexistente() {
        when(categoriaRepository.findById(9)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.desactivar(9));
    }

    @Test
    @DisplayName("listar cuenta los productos y los combos que usa cada categoria (tambien las que solo tienen combos)")
    void listarConConteoDeUso() {
        when(categoriaRepository.findAllByOrderByNombreAsc()).thenReturn(List.of(
                categoria(1, "Pan", true), categoria(2, "Promociones", true), categoria(3, "Vacia", false)));
        when(productoRepository.contarPorCategoria()).thenReturn(List.<Object[]>of(new Object[]{1, 5L, 4L}));
        when(comboRepository.contarPorCategoria()).thenReturn(List.<Object[]>of(new Object[]{2, 3L, 2L}));

        List<CategoriaResponse> lista = service.listar();

        assertEquals(3, lista.size());
        assertEquals(5, lista.get(0).getProductos());
        assertEquals(4, lista.get(0).getProductosActivos());
        assertEquals(0, lista.get(0).getCombos());
        assertEquals(0, lista.get(1).getProductos());
        assertEquals(3, lista.get(1).getCombos());
        assertEquals(2, lista.get(1).getCombosActivos());
        assertEquals(0, lista.get(2).getProductos());
        assertEquals(0, lista.get(2).getCombos());
        assertFalse(lista.get(2).getActivo());
        assertNull(lista.get(2).getDescripcion());
    }
}
