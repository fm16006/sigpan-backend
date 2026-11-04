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
import ues.edu.sv.panaderia.modelo.dto.request.CajaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajaAdminResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.TurnoCajaRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CajaServiceTest {

    @Mock private CajaRepository cajaRepository;
    @Mock private TurnoCajaRepository turnoRepository;
    @Mock private InventarioSucursalService inventarioSucursalService;
    @Mock private LogService logService;

    private CajaService service;

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").build();
    private Caja caja01;

    @BeforeEach
    void preparar() {
        service = new CajaService(cajaRepository, turnoRepository, inventarioSucursalService, logService,
                new ObjectMapper());
        caja01 = Caja.builder().id(10).sucursal(principal).nombre("Caja 01").codigo("C01").activo(true).build();
        lenient().when(inventarioSucursalService.principal()).thenReturn(principal);
        lenient().when(cajaRepository.findByIdAndSucursalId(10, 1)).thenReturn(Optional.of(caja01));
        lenient().when(turnoRepository.findFirstByCajaIdAndEstado(any(), any())).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Agregar una caja le asigna el siguiente codigo libre")
    void crearAsignaCodigo() throws Exception {
        when(cajaRepository.findFirstBySucursalIdAndNombreIgnoreCase(1, "Caja 02")).thenReturn(Optional.empty());
        when(cajaRepository.findBySucursalIdOrderByIdAsc(1)).thenReturn(List.of(caja01));
        when(cajaRepository.existsBySucursalIdAndCodigo(1, "C02")).thenReturn(false);
        when(cajaRepository.save(any(Caja.class))).thenAnswer(i -> {
            Caja c = i.getArgument(0);
            c.setId(11);
            return c;
        });

        CajaAdminResponse caja = service.crear(new CajaRequest("  Caja   02 "));

        ArgumentCaptor<Caja> guardada = ArgumentCaptor.forClass(Caja.class);
        verify(cajaRepository).save(guardada.capture());
        assertEquals("Caja 02", guardada.getValue().getNombre());
        assertEquals("C02", guardada.getValue().getCodigo());
        assertTrue(caja.getActivo());
        assertFalse(caja.getOcupada());
    }

    @Test
    @DisplayName("No se agrega una caja con el nombre de otra, aunque este quitada")
    void crearDuplicada() {
        caja01.setActivo(false);
        when(cajaRepository.findFirstBySucursalIdAndNombreIgnoreCase(1, "caja 01")).thenReturn(Optional.of(caja01));

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> service.crear(new CajaRequest("caja 01")));
        assertTrue(error.getMessage().contains("Activala"));
        verify(cajaRepository, never()).save(any());
    }

    @Test
    @DisplayName("No se quita una caja con un turno abierto")
    void quitarOcupada() {
        Usuario ana = Usuario.builder().id(7).nombre("Ana").build();
        when(turnoRepository.findFirstByCajaIdAndEstado(10, TurnoCaja.ABIERTO))
                .thenReturn(Optional.of(TurnoCaja.builder().id(5).caja(caja01).usuario(ana).build()));

        ConflictoException error = assertThrows(ConflictoException.class, () -> service.desactivar(10));
        assertTrue(error.getMessage().contains("Ana"));
        assertTrue(caja01.getActivo());
    }

    @Test
    @DisplayName("No se quita la unica caja activa")
    void quitarUltima() {
        when(cajaRepository.countBySucursalIdAndActivoTrue(1)).thenReturn(1L);

        assertThrows(ConflictoException.class, () -> service.desactivar(10));
        assertTrue(caja01.getActivo());
    }

    @Test
    @DisplayName("Quitar y volver a activar una caja libre")
    void quitarYActivar() throws Exception {
        when(cajaRepository.countBySucursalIdAndActivoTrue(1)).thenReturn(2L);

        assertFalse(service.desactivar(10).getActivo());
        assertTrue(service.activar(10).getActivo());
        verify(logService, times(2)).guardar(any(String.class), any(String.class), any(String.class));
    }

    @Test
    @DisplayName("Renombrar no choca consigo misma pero si con otra caja")
    void renombrar() throws Exception {
        Caja caja02 = Caja.builder().id(11).sucursal(principal).nombre("Caja 02").activo(true).build();
        when(cajaRepository.findFirstBySucursalIdAndNombreIgnoreCase(1, "Caja 02")).thenReturn(Optional.of(caja02));
        when(cajaRepository.findFirstBySucursalIdAndNombreIgnoreCase(1, "CAJA 01")).thenReturn(Optional.of(caja01));

        assertThrows(ConflictoException.class, () -> service.renombrar(10, new CajaRequest("Caja 02")));
        assertEquals("CAJA 01", service.renombrar(10, new CajaRequest("CAJA 01")).getNombre());
    }

    @Test
    @DisplayName("Una caja de otra sucursal no existe")
    void otraSucursal() {
        when(cajaRepository.findByIdAndSucursalId(99, 1)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.activar(99));
    }
}
