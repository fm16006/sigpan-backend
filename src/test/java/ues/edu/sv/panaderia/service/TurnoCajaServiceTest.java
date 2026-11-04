package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;
import ues.edu.sv.panaderia.config.RelojConfig;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.AperturaTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CambioCajeroRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CierreTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajeroDisponibleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.EstadoCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TurnoCajaResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.TurnoCajaCambio;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.TurnoCajaCambioRepository;
import ues.edu.sv.panaderia.repository.TurnoCajaRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TurnoCajaServiceTest {

    @Mock private TurnoCajaRepository turnoRepository;
    @Mock private CajaRepository cajaRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private VentaRepository ventaRepository;
    @Mock private InventarioSucursalService inventarioSucursalService;
    @Mock private LogService logService;
    @Mock private TurnoCajaCambioRepository cambioRepository;

    private TurnoCajaService service;

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").build();
    private final Caja caja = Caja.builder().id(10).sucursal(principal).nombre("Caja 01").activo(true).build();
    private final Usuario cajera = Usuario.builder().id(7).nombre("Ana").build();

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-10-10T15:00:00Z"), RelojConfig.ZONA_ESTABLECIMIENTO);
        service = new TurnoCajaService(turnoRepository, cajaRepository, usuarioRepository, ventaRepository,
                inventarioSucursalService, logService, new ObjectMapper().findAndRegisterModules(), reloj,
                cambioRepository);

        lenient().when(usuarioRepository.findById(7)).thenReturn(Optional.of(cajera));
        lenient().when(inventarioSucursalService.principal()).thenReturn(principal);
        lenient().when(cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(1)).thenReturn(Optional.of(caja));
        lenient().when(turnoRepository.save(any(TurnoCaja.class))).thenAnswer(i -> {
            TurnoCaja t = i.getArgument(0);
            t.setId(3);
            return t;
        });
    }

    @Test
    @DisplayName("abre el turno con el fondo inicial en la caja por defecto")
    void abre() throws Exception {
        TurnoCajaResponse turno = service.abrir(new AperturaTurnoRequest(null, new BigDecimal("50")), 7);

        assertEquals(TurnoCaja.ABIERTO, turno.getEstado());
        assertEquals(new BigDecimal("50.00"), turno.getFondoInicial());
        assertEquals(new BigDecimal("50.00"), turno.getEfectivoEsperado());
        assertEquals("Caja 01", turno.getCaja());
    }

    @Test
    @DisplayName("no abre un turno nuevo sin cerrar el anterior")
    void noAbreDosTurnos() {
        when(turnoRepository.findFirstByUsuarioIdAndEstado(7, TurnoCaja.ABIERTO)).thenReturn(Optional.of(turno()));

        assertThrows(ConflictoException.class,
                () -> service.abrir(new AperturaTurnoRequest(null, BigDecimal.TEN), 7));
        verify(turnoRepository, never()).save(any());
    }

    @Test
    @DisplayName("no abre en una caja que ya tiene turno de otro cajero")
    void cajaOcupada() {
        when(turnoRepository.findFirstByCajaIdAndEstado(10, TurnoCaja.ABIERTO)).thenReturn(Optional.of(turno()));

        assertThrows(ConflictoException.class,
                () -> service.abrir(new AperturaTurnoRequest(null, BigDecimal.TEN), 7));
    }

    @Test
    @DisplayName("al cerrar compara el contado con fondo mas efectivo neto y guarda la diferencia")
    void cierraConDiferencia() throws Exception {
        TurnoCaja turno = turno();
        when(turnoRepository.findById(3)).thenReturn(Optional.of(turno));
        when(ventaRepository.findByTurnoIdAndEstado(3, VentaService.COMPLETADA)).thenReturn(List.of(
                venta("10.00", "20.00", "10.00", "0.00"),
                venta("5.00", "0.00", "0.00", "5.00")));

        TurnoCajaResponse cerrado = service.cerrar(3, new CierreTurnoRequest(new BigDecimal("59.50"), null), 7, false);

        assertEquals(TurnoCaja.CERRADO, cerrado.getEstado());
        assertEquals(new BigDecimal("60.00"), cerrado.getEfectivoEsperado());
        assertEquals(new BigDecimal("-0.50"), cerrado.getDiferencia());
        assertEquals(new BigDecimal("5.00"), cerrado.getTarjetaVentas());
        assertEquals(2, cerrado.getCantidadVentas());
        // DEF-17: los totales quedan en el turno para que el corte no cambie despues.
        assertEquals(2, turno.getCantidadVentas());
        assertEquals(new BigDecimal("15.00"), turno.getTotalVentas());
        assertEquals(new BigDecimal("10.00"), turno.getEfectivoVentas());
    }

    @Test
    @DisplayName("un cajero no cierra el turno de otro ni uno ya cerrado")
    void cierreInvalido() {
        TurnoCaja turno = turno();
        when(turnoRepository.findById(3)).thenReturn(Optional.of(turno));
        CierreTurnoRequest cierre = new CierreTurnoRequest(BigDecimal.ONE, null);

        assertThrows(AccesoDenegadoException.class, () -> service.cerrar(3, cierre, 8, false));

        turno.setEstado(TurnoCaja.CERRADO);
        assertThrows(ConflictoException.class, () -> service.cerrar(3, cierre, 7, false));
    }

    @Test
    @DisplayName("HU-68: el administrador cierra el turno de otro cajero y queda registrado quien lo cerro")
    void adminCierraTurnoAjeno() throws Exception {
        Usuario admin = Usuario.builder().id(1).nombre("Admin").build();
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(admin));
        when(turnoRepository.findById(3)).thenReturn(Optional.of(turno()));
        when(ventaRepository.findByTurnoIdAndEstado(3, VentaService.COMPLETADA)).thenReturn(List.of());

        TurnoCajaResponse cerrado = service.cerrar(3, new CierreTurnoRequest(new BigDecimal("50.00"), null), 1, true);

        assertEquals(TurnoCaja.CERRADO, cerrado.getEstado());
        assertEquals("Ana", cerrado.getUsuario());
        assertEquals(1, cerrado.getCerradoPorId());
        assertEquals("Admin", cerrado.getCerradoPor());
        verify(logService).guardar(any(), contains("de Ana (lo cerro Admin)"), any());
    }

    @Test
    @DisplayName("HU-68: el estado de las cajas muestra quien ocupa cada una aunque haya abierto otro dia")
    void estadoCajas() {
        Caja libre = Caja.builder().id(11).sucursal(principal).nombre("Caja 02").codigo("C02").activo(true).build();
        TurnoCaja deAyer = turno();
        deAyer.setApertura(LocalDateTime.of(2026, 10, 9, 7, 30));
        when(cajaRepository.findBySucursalIdAndActivoTrueOrderByIdAsc(1)).thenReturn(List.of(caja, libre));
        when(turnoRepository.findFirstByCajaIdAndEstado(10, TurnoCaja.ABIERTO)).thenReturn(Optional.of(deAyer));
        when(turnoRepository.findFirstByCajaIdAndEstado(11, TurnoCaja.ABIERTO)).thenReturn(Optional.empty());
        lenient().when(ventaRepository.findByTurnoIdAndEstado(3, VentaService.COMPLETADA)).thenReturn(List.of());

        List<EstadoCajaResponse> conMontos = service.estadoCajas(true);

        assertTrue(conMontos.get(0).isOcupada());
        assertEquals("Ana", conMontos.get(0).getUsuario());
        assertEquals(3, conMontos.get(0).getTurnoId());
        assertEquals(LocalDateTime.of(2026, 10, 9, 7, 30), conMontos.get(0).getApertura());
        assertEquals(new BigDecimal("50.00"), conMontos.get(0).getTurno().getFondoInicial());
        assertFalse(conMontos.get(1).isOcupada());
        assertNull(conMontos.get(1).getUsuario());

        EstadoCajaResponse sinMontos = service.estadoCajas(false).get(0);
        assertTrue(sinMontos.isOcupada());
        assertEquals("Ana", sinMontos.getUsuario());
        assertNull(sinMontos.getTurno());
    }

    @Test
    @DisplayName("HU-68: el cajero pasa su turno a otro sin cerrarlo y queda registrado el cambio")
    void cambiaCajeroSinCerrar() throws Exception {
        Usuario beto = cajero(9, "Beto", Roles.CAJERO, true);
        TurnoCaja turno = turno();
        when(turnoRepository.findById(3)).thenReturn(Optional.of(turno));
        when(usuarioRepository.findById(9)).thenReturn(Optional.of(beto));
        when(turnoRepository.findFirstByUsuarioIdAndEstado(9, TurnoCaja.ABIERTO)).thenReturn(Optional.empty());

        TurnoCajaResponse entregado = service.cambiarCajero(3, new CambioCajeroRequest(9, " relevo de la tarde "), 7, false);

        assertEquals(TurnoCaja.ABIERTO, entregado.getEstado());
        assertEquals("Beto", entregado.getUsuario());
        assertEquals(beto, turno.getUsuario());
        ArgumentCaptor<TurnoCajaCambio> cambio = ArgumentCaptor.forClass(TurnoCajaCambio.class);
        verify(cambioRepository).save(cambio.capture());
        assertEquals("Ana", cambio.getValue().getAnterior().getNombre());
        assertEquals("Beto", cambio.getValue().getNuevo().getNombre());
        assertEquals("Ana", cambio.getValue().getRealizadoPor().getNombre());
        assertEquals("relevo de la tarde", cambio.getValue().getNota());
        assertEquals(LocalDateTime.of(2026, 10, 10, 9, 0), cambio.getValue().getFecha());
        verify(logService).guardar(any(), contains("de Ana a Beto (lo hizo Ana)"), any());
        verify(turnoRepository, never()).save(any(TurnoCaja.class));
    }

    @Test
    @DisplayName("HU-68: no se pasa la caja a uno mismo, a alguien sin rol de caja o con otro turno abierto")
    void cambioCajeroInvalido() {
        TurnoCaja turno = turno();
        when(turnoRepository.findById(3)).thenReturn(Optional.of(turno));
        Usuario cliente = cajero(20, "Cliente", Roles.CLIENTE, true);
        Usuario inactivo = cajero(21, "Inactivo", Roles.CAJERO, false);
        Usuario ocupado = cajero(22, "Ocupado", Roles.CAJERO, true);
        when(usuarioRepository.findById(20)).thenReturn(Optional.of(cliente));
        when(usuarioRepository.findById(21)).thenReturn(Optional.of(inactivo));
        when(usuarioRepository.findById(22)).thenReturn(Optional.of(ocupado));
        when(turnoRepository.findFirstByUsuarioIdAndEstado(22, TurnoCaja.ABIERTO)).thenReturn(Optional.of(
                TurnoCaja.builder().id(5).caja(caja).usuario(ocupado).build()));

        assertThrows(SolicitudInvalidaException.class, () -> service.cambiarCajero(3, new CambioCajeroRequest(7, null), 7, false));
        assertThrows(SolicitudInvalidaException.class, () -> service.cambiarCajero(3, new CambioCajeroRequest(20, null), 7, false));
        assertThrows(SolicitudInvalidaException.class, () -> service.cambiarCajero(3, new CambioCajeroRequest(21, null), 7, false));
        assertThrows(ConflictoException.class, () -> service.cambiarCajero(3, new CambioCajeroRequest(22, null), 7, false));
        // Otro cajero no entrega un turno ajeno.
        assertThrows(AccesoDenegadoException.class, () -> service.cambiarCajero(3, new CambioCajeroRequest(22, null), 8, false));
        turno.setEstado(TurnoCaja.CERRADO);
        assertThrows(ConflictoException.class, () -> service.cambiarCajero(3, new CambioCajeroRequest(22, null), 7, false));
        verify(cambioRepository, never()).save(any());
    }

    @Test
    @DisplayName("HU-68: los cajeros disponibles son el personal de caja activo sin otro turno abierto")
    void cajerosDisponibles() {
        Usuario beto = cajero(9, "Beto", Roles.CAJERO, true);
        when(usuarioRepository.findByActivoTrueAndRolNombreInOrderByNombreAsc(List.of(Roles.CAJERO, Roles.ADMINISTRADOR)))
                .thenReturn(List.of(cajero(7, "Ana", Roles.CAJERO, true), beto));
        when(turnoRepository.findFirstByUsuarioIdAndEstado(7, TurnoCaja.ABIERTO)).thenReturn(Optional.of(turno()));
        when(turnoRepository.findFirstByUsuarioIdAndEstado(9, TurnoCaja.ABIERTO)).thenReturn(Optional.empty());

        List<CajeroDisponibleResponse> disponibles = service.cajerosDisponibles(true);

        assertEquals(1, disponibles.size());
        assertEquals("Beto", disponibles.get(0).getNombre());
        assertEquals(Roles.CAJERO, disponibles.get(0).getRol());
        // Para filtrar los cortes sirven todos, tengan o no un turno abierto.
        assertEquals(2, service.cajerosDisponibles(false).size());
    }

    private static Usuario cajero(int id, String nombre, String rol, boolean activo) {
        return Usuario.builder().id(id).nombre(nombre).activo(activo).rol(Rol.builder().nombre(rol).build()).build();
    }

    private TurnoCaja turno() {
        return TurnoCaja.builder().id(3).caja(caja).usuario(cajera).apertura(LocalDateTime.of(2026, 10, 10, 8, 0))
                .fondoInicial(new BigDecimal("50.00")).build();
    }

    private static Venta venta(String total, String recibido, String cambio, String tarjeta) {
        return Venta.builder().total(new BigDecimal(total)).efectivoRecibido(new BigDecimal(recibido))
                .cambio(new BigDecimal(cambio)).montoTarjeta(new BigDecimal(tarjeta)).build();
    }
}
