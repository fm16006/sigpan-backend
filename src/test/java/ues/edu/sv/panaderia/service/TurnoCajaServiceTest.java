package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.config.RelojConfig;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.AperturaTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CierreTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.TurnoCajaResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.repository.CajaRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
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

    private TurnoCajaService service;

    private final Sucursal principal = Sucursal.builder().id(1).nombre("Principal").build();
    private final Caja caja = Caja.builder().id(10).sucursal(principal).nombre("Caja 01").activo(true).build();
    private final Usuario cajera = Usuario.builder().id(7).nombre("Ana").build();

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(Instant.parse("2026-10-10T15:00:00Z"), RelojConfig.ZONA_ESTABLECIMIENTO);
        service = new TurnoCajaService(turnoRepository, cajaRepository, usuarioRepository, ventaRepository,
                inventarioSucursalService, logService, new ObjectMapper().findAndRegisterModules(), reloj);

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

    private TurnoCaja turno() {
        return TurnoCaja.builder().id(3).caja(caja).usuario(cajera).apertura(LocalDateTime.of(2026, 10, 10, 8, 0))
                .fondoInicial(new BigDecimal("50.00")).build();
    }

    private static Venta venta(String total, String recibido, String cambio, String tarjeta) {
        return Venta.builder().total(new BigDecimal(total)).efectivoRecibido(new BigDecimal(recibido))
                .cambio(new BigDecimal(cambio)).montoTarjeta(new BigDecimal(tarjeta)).build();
    }
}
