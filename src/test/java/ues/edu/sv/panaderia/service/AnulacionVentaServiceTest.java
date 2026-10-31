package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.AnulacionVentaRequest;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnulacionVentaServiceTest {

    @Mock private VentaRepository ventaRepository;
    @Mock private VentaDetalleRepository ventaDetalleRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private MovimientoInventarioService movimientoInventarioService;
    @Mock private InventarioSucursalService inventarioSucursalService;
    @Mock private LogService logService;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-10-29T15:00:00Z"), ZoneId.of("UTC"));
    private AnulacionVentaService service;
    private Venta venta;

    @BeforeEach
    void preparar() {
        service = new AnulacionVentaService(ventaRepository, ventaDetalleRepository, usuarioRepository, passwordEncoder,
                movimientoInventarioService, inventarioSucursalService, new VentaMapper(), new VentaDetalleMapper(),
                logService, reloj);
        venta = Venta.builder().id(5).tipo(VentaService.TIPO_MOSTRADOR).estado(VentaService.COMPLETADA)
                .usuario(Usuario.builder().id(2).build()).fecha(LocalDateTime.now(reloj)).total(new BigDecimal("3.00")).build();
        when(ventaRepository.findById(5)).thenReturn(Optional.of(venta));
    }

    @Test
    @DisplayName("HU-37: el administrador anula, se devuelve el inventario y queda el motivo")
    void adminAnula() throws Exception {
        Producto pan = Producto.builder().id(1).nombre("Pan").build();
        VentaDetalle linea = VentaDetalle.builder().venta(venta).producto(pan).cantidad(3).precio(new BigDecimal("1.00")).subtotal(new BigDecimal("3.00")).costoUnitario(new BigDecimal("0.20")).build();
        when(ventaDetalleRepository.findByVentaId(5)).thenReturn(List.of(linea));
        when(inventarioSucursalService.productoEn(pan)).thenReturn(InventarioProducto.builder().id(9).build());

        service.anular(5, new AnulacionVentaRequest("cobro duplicado", null, null), 1, true);

        assertEquals(VentaService.ANULADA, venta.getEstado());
        assertEquals("cobro duplicado", venta.getMotivoAnulacion());
        assertEquals(1, venta.getAutorizadaPor());
        verify(movimientoInventarioService).crear(any(ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest.class));
    }

    @Test
    @DisplayName("HU-37: el cajero sin autorizacion valida no anula")
    void cajeroSinAutorizacion() {
        when(usuarioRepository.findByEmail("admin@pan.sv")).thenReturn(Optional.of(Usuario.builder().id(1).activo(true)
                .password("hash").rol(Rol.builder().nombre("ADMINISTRADOR").build()).build()));
        when(passwordEncoder.matches("mala", "hash")).thenReturn(false);

        assertThrows(AccesoDenegadoException.class, () ->
                service.anular(5, new AnulacionVentaRequest("error", "admin@pan.sv", "mala"), 2, false));
        assertEquals(VentaService.COMPLETADA, venta.getEstado());
    }

    @Test
    @DisplayName("Una venta anulada no se anula dos veces")
    void yaAnulada() {
        venta.setEstado(VentaService.ANULADA);

        assertThrows(ConflictoException.class, () ->
                service.anular(5, new AnulacionVentaRequest("x", null, null), 1, true));
    }
}
