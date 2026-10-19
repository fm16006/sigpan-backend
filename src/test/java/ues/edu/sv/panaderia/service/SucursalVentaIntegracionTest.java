package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.modelo.dto.response.CorteCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Prueba contra PostgreSQL real: datos sembrados por V19 y filtros del corte y del listado. */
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
    @DisplayName("el corte y el listado filtran por sucursal y por caja")
    void filtrosPorSucursalYCaja() {
        Sucursal principal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc().orElseThrow();
        Caja caja01 = cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(principal.getId()).orElseThrow();
        Caja caja02 = cajaRepository.save(Caja.builder().sucursal(principal).nombre("Caja 02").codigo("C02").build());
        Sucursal norte = sucursalRepository.save(Sucursal.builder().nombre("Norte").codigo("NOR").build());
        Caja cajaNorte = cajaRepository.save(Caja.builder().sucursal(norte).nombre("Caja 01").codigo("C01").build());

        Rol rol = rolRepository.findByNombre("CAJERO")
                .orElseGet(() -> rolRepository.save(Rol.builder().nombre("CAJERO").build()));
        Usuario cajera = usuarioRepository.save(Usuario.builder().nombre("Cajera Principal")
                .email("cajera-principal@prueba.com").password("x").rol(rol).sucursal(principal).build());
        Usuario cajero = usuarioRepository.save(Usuario.builder().nombre("Cajero Norte")
                .email("cajero-norte@prueba.com").password("x").rol(rol).sucursal(norte).build());

        venta(cajera, principal, caja01, "10.00");
        venta(cajera, principal, caja02, "20.00");
        venta(cajero, norte, cajaNorte, "40.00");

        CorteCajaResponse todo = ventaService.corte(DIA, 0, true, null, null);
        assertEquals(3, todo.getCantidadVentas());
        assertEquals(0, new BigDecimal("70.00").compareTo(todo.getTotal()));

        CorteCajaResponse deNorte = ventaService.corte(DIA, 0, true, norte.getId(), null);
        assertEquals(1, deNorte.getCantidadVentas());
        assertEquals("Norte", deNorte.getVentas().get(0).getSucursal());
        assertEquals("Caja 01", deNorte.getVentas().get(0).getCaja());

        CorteCajaResponse deCaja02 = ventaService.corte(DIA, 0, true, principal.getId(), caja02.getId());
        assertEquals(1, deCaja02.getCantidadVentas());
        assertEquals(0, new BigDecimal("20.00").compareTo(deCaja02.getTotal()));

        // El cajero queda en su sucursal y solo ve sus ventas.
        CorteCajaResponse propio = ventaService.corte(DIA, cajera.getId(), false, null, null);
        assertEquals(2, propio.getCantidadVentas());
        assertEquals(0, new BigDecimal("30.00").compareTo(propio.getTotal()));
        assertThrows(AccesoDenegadoException.class,
                () -> ventaService.corte(DIA, cajera.getId(), false, norte.getId(), null));

        List<VentaResponse> listado = ventaService.listar(principal.getId(), caja01.getId());
        assertEquals(1, listado.size());
        assertEquals(0, new BigDecimal("10.00").compareTo(listado.get(0).getTotal()));
        assertEquals(1, ventaService.listar(norte.getId(), null).size());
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
