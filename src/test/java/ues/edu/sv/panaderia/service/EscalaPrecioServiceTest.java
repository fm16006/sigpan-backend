package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.EscalaPrecioRequest;
import ues.edu.sv.panaderia.modelo.entity.EscalaPrecio;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.EscalaPrecioMapper;
import ues.edu.sv.panaderia.repository.EscalaPrecioRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EscalaPrecioServiceTest {

    @Mock
    private EscalaPrecioRepository repository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private LogService logService;

    private EscalaPrecioService service;
    private Producto pan;

    @BeforeEach
    void preparar() {
        service = new EscalaPrecioService(repository, productoRepository, new EscalaPrecioMapper(),
                logService, new ObjectMapper());
        pan = Producto.builder().id(1).nombre("Pan frances").activo(true).build();
        lenient().when(productoRepository.findById(1)).thenReturn(Optional.of(pan));
    }

    private EscalaPrecio tramo(int id, int cantidad, String precio) {
        return EscalaPrecio.builder().id(id).producto(pan).cantidadMinima(cantidad)
                .precioUnitario(new BigDecimal(precio)).activo(true).build();
    }

    private EscalaPrecioRequest solicitud(int cantidad, String precio) {
        return EscalaPrecioRequest.builder().productoId(1).cantidadMinima(cantidad)
                .precioUnitario(new BigDecimal(precio)).build();
    }

    @Test
    @DisplayName("no permite dos tramos activos con la misma cantidad minima")
    void rechazaTraslape() {
        when(repository.findByProductoIdOrderByCantidadMinimaAsc(1))
                .thenReturn(List.of(tramo(1, 6, "2.50")));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.crear(solicitud(6, "2.00")));

        assertTrue(error.getMessage().contains("traslaparse"), error.getMessage());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("el precio debe bajar al subir la cantidad")
    void rechazaPrecioQueNoBaja() {
        when(repository.findByProductoIdOrderByCantidadMinimaAsc(1))
                .thenReturn(List.of(tramo(1, 3, "3.00"), tramo(2, 6, "2.50")));

        // desde 9 unidades a 2.80: sube respecto de 6 unidades (2.50)
        assertThrows(SolicitudInvalidaException.class, () -> service.crear(solicitud(9, "2.80")));
        // desde 4 unidades a 3.10: sube respecto de 3 unidades (3.00)
        assertThrows(SolicitudInvalidaException.class, () -> service.crear(solicitud(4, "3.10")));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("acepta un tramo que queda entre dos tramos con precios decrecientes")
    void aceptaTramoIntermedio() throws Exception {
        when(repository.findByProductoIdOrderByCantidadMinimaAsc(1))
                .thenReturn(List.of(tramo(1, 3, "3.00"), tramo(2, 6, "2.50")));
        when(repository.save(any(EscalaPrecio.class))).thenAnswer(invocacion -> {
            EscalaPrecio escala = invocacion.getArgument(0);
            escala.setId(10);
            return escala;
        });

        var creada = service.crear(solicitud(4, "2.75"));

        assertEquals(4, creada.getCantidadMinima());
        verify(repository).save(any(EscalaPrecio.class));
    }

    @Test
    @DisplayName("un tramo inactivo no se valida contra los demas")
    void tramoInactivoNoValida() throws Exception {
        when(repository.save(any(EscalaPrecio.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        EscalaPrecioRequest inactivo = EscalaPrecioRequest.builder().productoId(1).cantidadMinima(6)
                .precioUnitario(new BigDecimal("9.00")).activo(false).build();

        assertDoesNotThrow(() -> service.crear(inactivo));
    }
}
