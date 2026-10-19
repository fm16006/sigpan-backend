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
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.ProductoMapper;
import ues.edu.sv.panaderia.repository.CategoriaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    private InventarioProductoRepository inventarioProductoRepository;

    @Mock
    private LogService logService;

    private ProductoService service;
    private Categoria categoria;

    @BeforeEach
    void preparar() {
        service = new ProductoService(
                productoRepository,
                categoriaRepository,
                inventarioProductoRepository,
                new ProductoMapper(),
                logService,
                new ObjectMapper().findAndRegisterModules()
        );
        categoria = Categoria.builder().id(1).nombre("Pan").build();
        lenient().when(productoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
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
