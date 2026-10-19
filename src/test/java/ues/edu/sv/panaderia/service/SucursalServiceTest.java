package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.request.CajaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.SucursalRequest;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.mapper.SucursalMapper;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SucursalServiceTest {

    @Mock
    private SucursalRepository sucursalRepository;

    @Mock
    private CajaRepository cajaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private LogService logService;

    private SucursalService service;

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").codigo("PRI").build();
    private final Caja caja01 = Caja.builder().id(10).sucursal(principal).nombre("Caja 01").codigo("C01").build();

    @BeforeEach
    void preparar() {
        service = new SucursalService(sucursalRepository, cajaRepository, usuarioRepository,
                new SucursalMapper(), new UsuarioMapper(mock(PasswordEncoder.class)), logService);

        lenient().when(sucursalRepository.findById(1)).thenReturn(Optional.of(principal));
        lenient().when(sucursalRepository.save(any(Sucursal.class))).thenAnswer(i -> {
            Sucursal s = i.getArgument(0);
            if (s.getId() == null) {
                s.setId(2);
            }
            return s;
        });
        lenient().when(cajaRepository.save(any(Caja.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(cajaRepository.findBySucursalIdOrderByCodigoAsc(1)).thenReturn(List.of(caja01));
        lenient().when(cajaRepository.findByIdAndSucursalId(10, 1)).thenReturn(Optional.of(caja01));
    }

    private SucursalRequest solicitud(String codigo) {
        return SucursalRequest.builder().nombre("  Norte ").codigo(codigo).direccion(" ").build();
    }

    @Test
    @DisplayName("crear una sucursal normaliza el codigo, la deja activa y le crea Caja 01")
    void creaConCajaInicial() throws Exception {
        SucursalResponse creada = service.crear(solicitud("nor"));

        assertEquals("NOR", creada.getCodigo());
        assertEquals("Norte", creada.getNombre());
        assertTrue(creada.getActivo());

        ArgumentCaptor<Caja> caja = ArgumentCaptor.forClass(Caja.class);
        verify(cajaRepository).save(caja.capture());
        assertEquals("Caja 01", caja.getValue().getNombre());
        assertEquals("C01", caja.getValue().getCodigo());
        verify(logService).registrarCambio(eq("REGISTRO_INFORMACION"), anyString(), eq(null), any());
    }

    @Test
    @DisplayName("el codigo de sucursal es unico sin importar mayusculas")
    void codigoRepetido() {
        when(sucursalRepository.existsByCodigoIgnoreCase("pri")).thenReturn(true);

        assertThrows(ConflictoException.class, () -> service.crear(solicitud("pri")));
        verify(sucursalRepository, never()).save(any());
    }

    @Test
    @DisplayName("no se desactiva la unica sucursal activa")
    void noDesactivaLaUnica() {
        principal.setActivo(true);
        when(sucursalRepository.countByActivoTrue()).thenReturn(1L);

        assertThrows(ConflictoException.class, () -> service.desactivar(1));
        assertTrue(principal.getActivo());
    }

    @Test
    @DisplayName("no se desactiva una sucursal con usuarios activos")
    void noDesactivaConUsuarios() {
        when(sucursalRepository.countByActivoTrue()).thenReturn(2L);
        when(usuarioRepository.countBySucursalIdAndActivoTrue(1)).thenReturn(3L);

        ConflictoException error = assertThrows(ConflictoException.class, () -> service.desactivar(1));
        assertTrue(error.getMessage().contains("3"));
    }

    @Test
    @DisplayName("desactivar una sucursal sin usuarios la deja inactiva y lo registra")
    void desactiva() throws Exception {
        when(sucursalRepository.countByActivoTrue()).thenReturn(2L);
        when(usuarioRepository.countBySucursalIdAndActivoTrue(1)).thenReturn(0L);

        service.desactivar(1);

        assertFalse(principal.getActivo());
        verify(logService).registrarCambio(eq("ELIMINAR_INFORMACION"), anyString(), any(), any());
    }

    @Test
    @DisplayName("el codigo y el nombre de caja son unicos dentro de la sucursal")
    void cajaRepetida() {
        when(cajaRepository.existsBySucursalIdAndCodigoIgnoreCase(1, "c01")).thenReturn(true);
        assertThrows(ConflictoException.class,
                () -> service.crearCaja(1, CajaRequest.builder().nombre("Otra").codigo("c01").build()));

        when(cajaRepository.existsBySucursalIdAndNombreIgnoreCase(1, "Caja 01")).thenReturn(true);
        assertThrows(ConflictoException.class,
                () -> service.crearCaja(1, CajaRequest.builder().nombre("Caja 01").codigo("C02").build()));
    }

    @Test
    @DisplayName("crear una caja la deja activa con el codigo en mayusculas")
    void creaCaja() throws Exception {
        var creada = service.crearCaja(1, CajaRequest.builder().nombre("Caja 02").codigo("c02").build());

        assertEquals("C02", creada.getCodigo());
        assertEquals(1, creada.getSucursalId());
        assertTrue(creada.getActivo());
    }

    @Test
    @DisplayName("la sucursal conserva al menos una caja activa")
    void ultimaCajaActiva() {
        when(cajaRepository.countBySucursalIdAndActivoTrue(1)).thenReturn(1L);

        assertThrows(ConflictoException.class, () -> service.desactivarCaja(1, 10));
        assertThrows(ConflictoException.class, () -> service.actualizarCaja(1, 10,
                CajaRequest.builder().nombre("Caja 01").codigo("C01").activo(false).build()));
        assertTrue(caja01.getActivo());
    }

    @Test
    @DisplayName("desactivar una caja cuando hay otra activa funciona")
    void desactivaCaja() throws Exception {
        when(cajaRepository.countBySucursalIdAndActivoTrue(1)).thenReturn(2L);

        service.desactivarCaja(1, 10);

        assertFalse(caja01.getActivo());
    }

    @Test
    @DisplayName("una caja que no es de la sucursal no se encuentra")
    void cajaAjena() {
        assertThrows(RecursoNoEncontradoException.class, () -> service.desactivarCaja(1, 99));
    }

    @Test
    @DisplayName("mi sucursal devuelve la del usuario con sus cajas activas")
    void miSucursal() {
        Usuario cajero = Usuario.builder().id(7).sucursal(principal).build();
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(cajero));
        when(cajaRepository.findBySucursalIdAndActivoTrueOrderByIdAsc(1)).thenReturn(List.of(caja01));

        SucursalResponse mia = service.miSucursal(7);

        assertEquals("Principal", mia.getNombre());
        assertEquals(1, mia.getCajas().size());
    }

    @Test
    @DisplayName("mi sucursal falla si el usuario no tiene sucursal")
    void miSucursalSinAsignar() {
        when(usuarioRepository.findById(8)).thenReturn(Optional.of(Usuario.builder().id(8).build()));

        assertThrows(RecursoNoEncontradoException.class, () -> service.miSucursal(8));
    }
}
