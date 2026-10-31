package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaRequest;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.FormulaMapper;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FormulaServiceTest {

    @Mock
    private FormulaRepository formulaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private LogService logService;

    private FormulaService service;
    private Producto gaseosa;

    @BeforeEach
    void preparar() {
        service = new FormulaService(formulaRepository, productoRepository, new FormulaMapper(),
                logService, new ObjectMapper().findAndRegisterModules(), versionService);
        gaseosa = Producto.builder().id(70).nombre("Gaseosa").tipo(TipoProducto.REVENTA).build();
    }

    @org.mockito.Mock
    private FormulaVersionService versionService;

    private FormulaRequest solicitud() {
        return FormulaRequest.builder().nombre("Base").descripcion("Base")
                .cantidadProduccion(BigDecimal.TEN).productoId(70).build();
    }

    @Test
    @DisplayName("Un producto de reventa no admite fórmula al crear")
    void crearFormulaDeReventa() {
        when(productoRepository.findById(70)).thenReturn(Optional.of(gaseosa));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.crear(solicitud()));

        assertTrue(error.getMessage().contains("reventa"));
        verify(formulaRepository, never()).save(any());
    }

    @Test
    @DisplayName("No se puede mover una fórmula a un producto de reventa")
    void actualizarFormulaHaciaReventa() {
        Producto pan = Producto.builder().id(1).nombre("Pan").build();
        Formula existente = Formula.builder().id(5).nombre("Base").producto(pan).build();
        when(formulaRepository.findById(5)).thenReturn(Optional.of(existente));
        when(productoRepository.findById(70)).thenReturn(Optional.of(gaseosa));

        assertThrows(SolicitudInvalidaException.class, () -> service.actualizar(5, solicitud()));

        verify(formulaRepository, never()).save(any());
    }
}
