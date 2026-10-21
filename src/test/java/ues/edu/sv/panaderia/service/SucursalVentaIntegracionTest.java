package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.response.CorteCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.RolRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prueba contra PostgreSQL real: la sucursal unica sembrada por V19, su caja y el corte. */
@SpringBootTest
@Transactional
class SucursalVentaIntegracionTest {

    private static final LocalDate DIA = LocalDate.of(2026, 3, 15);

    @Autowired
    private SucursalRepository sucursalRepository;

    @Autowired
    private CajaRepository cajaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private VentaRepository ventaRepository;

    @Autowired
    private VentaService ventaService;

    @Autowired
    private SucursalService sucursalService;

    @Test
    @DisplayName("V19 siembra la sucursal Principal con su Caja 01")
    void migracionSiembraPrincipal() {
        Sucursal principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();

        assertEquals("PRI", principal.getCodigo());
        assertEquals("Principal", principal.getNombre());
        Caja caja = cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(principal.getId()).orElseThrow();
        assertEquals("Caja 01", caja.getNombre());
    }

    @Test
    @DisplayName("mi-sucursal devuelve la Principal con sus cajas activas, sin depender del usuario")
    void miSucursalEsLaPrincipal() {
        SucursalResponse mia = sucursalService.miSucursal();

        assertEquals("Principal", mia.getNombre());
        assertEquals("PRI", mia.getCodigo());
        assertTrue(mia.getCajas().stream().anyMatch(c -> "Caja 01".equals(c.getNombre()) && "C01".equals(c.getCodigo())));
        assertTrue(mia.getCajas().stream().allMatch(c -> Boolean.TRUE.equals(c.getActivo())));
    }

    @Test
    @DisplayName("el corte: el administrador ve todas las ventas del dia y el cajero solo las suyas")
    void cortePorUsuario() {
        Sucursal principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();
        Caja caja01 = cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(principal.getId()).orElseThrow();

        Rol rol = rolRepository.findByNombre("CAJERO")
                .orElseGet(() -> rolRepository.save(Rol.builder().nombre("CAJERO").build()));
        Usuario cajera = usuarioRepository.save(Usuario.builder().nombre("Cajera Una")
                .email("cajera-una@prueba.com").password("x").rol(rol).sucursal(principal).build());
        Usuario cajero = usuarioRepository.save(Usuario.builder().nombre("Cajero Dos")
                .email("cajero-dos@prueba.com").password("x").rol(rol).sucursal(principal).build());

        venta(cajera, principal, caja01, "10.00");
        venta(cajera, principal, caja01, "20.00");
        venta(cajero, principal, caja01, "40.00");

        CorteCajaResponse todo = ventaService.corte(DIA, 0, true);
        assertEquals(3, todo.getCantidadVentas());
        assertEquals(0, new BigDecimal("70.00").compareTo(todo.getTotal()));
        assertEquals("Caja 01", todo.getVentas().get(0).getCaja());

        CorteCajaResponse propio = ventaService.corte(DIA, cajera.getId(), false);
        assertEquals(2, propio.getCantidadVentas());
        assertEquals(0, new BigDecimal("30.00").compareTo(propio.getTotal()));
    }

    private void venta(Usuario usuario, Sucursal sucursal, Caja caja, String total) {
        ventaRepository.save(Venta.builder()
                .usuario(usuario)
                .sucursal(sucursal)
                .caja(caja)
                .tipo(VentaService.TIPO_MOSTRADOR)
                .estado(VentaService.COMPLETADA)
                .fecha(LocalDateTime.of(DIA, LocalTime.NOON))
                .subtotal(new BigDecimal(total))
                .total(new BigDecimal(total))
                .build());
    }
}
