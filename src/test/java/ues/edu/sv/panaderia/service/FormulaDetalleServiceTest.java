package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.FormulaDetalleRequest;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.FormulaDetalle;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.FormulaDetalleMapper;
import ues.edu.sv.panaderia.repository.FormulaDetalleRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FormulaDetalleServiceTest {

    @Mock
    private FormulaDetalleRepository formulaDetalleRepository;

    @Mock
    private FormulaRepository formulaRepository;

    @Mock
    private MateriaPrimaRepository materiaPrimaRepository;

    @Mock
    private LogService logService;

    private FormulaDetalleService service;
    private Formula formula;
    private MateriaPrima harina;

    @org.mockito.Mock
    private FormulaVersionService versionService;

    @BeforeEach
    void preparar() {
        service = new FormulaDetalleService(
                formulaDetalleRepository,
                formulaRepository,
                materiaPrimaRepository,
                new FormulaDetalleMapper(),
                logService,
                new ObjectMapper().findAndRegisterModules(),
                versionService
        );

        Producto producto = Producto.builder().id(1).nombre("Pan frances").build();
        formula = Formula.builder().id(2).nombre("Pan frances base").producto(producto)
                .cantidadProduccion(new BigDecimal("20")).build();
        harina = MateriaPrima.builder().id(5).nombre("Harina").unidadMedida("kg").build();

        lenient().when(formulaRepository.findById(2)).thenReturn(Optional.of(formula));
        lenient().when(materiaPrimaRepository.findById(5)).thenReturn(Optional.of(harina));
    }

    @Test
    @DisplayName("Una unidad distinta a la base del insumo se rechaza al crear")
    void unidadIncompatibleAlCrear() {
        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> service.crear(solicitud("lb")));

        assertEquals("La unidad 'lb' no es compatible con la unidad base del insumo 'kg'",
                error.getMessage());
        verify(formulaDetalleRepository, never()).save(any());
    }

    @Test
    @DisplayName("Una unidad distinta a la base del insumo se rechaza al actualizar")
    void unidadIncompatibleAlActualizar() {
        FormulaDetalle existente = FormulaDetalle.builder().id(9).formula(formula)
                .materiaPrima(harina).cantidad(BigDecimal.ONE).unidadMedida("kg").build();
        when(formulaDetalleRepository.findById(9)).thenReturn(Optional.of(existente));

        assertThrows(SolicitudInvalidaException.class, () -> service.actualizar(9, solicitud("g")));

        verify(formulaDetalleRepository, never()).save(any());
    }

    @Test
    @DisplayName("La unidad se compara sin distinguir mayusculas y se guarda la unidad base")
    void unidadCompatibleSeGuardaBase() throws Exception {
        when(formulaDetalleRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.crear(solicitud(" KG "));

        ArgumentCaptor<FormulaDetalle> guardado = ArgumentCaptor.forClass(FormulaDetalle.class);
        verify(formulaDetalleRepository).save(guardado.capture());
        assertEquals("kg", guardado.getValue().getUnidadMedida());
    }

    private FormulaDetalleRequest solicitud(String unidad) {
        return FormulaDetalleRequest.builder()
                .formulaId(2)
                .materiaPrimaId(5)
                .cantidad(new BigDecimal("2"))
                .unidadMedida(unidad)
                .build();
    }
}
