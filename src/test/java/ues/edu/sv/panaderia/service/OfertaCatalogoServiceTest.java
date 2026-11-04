package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.config.RelojConfig;
import ues.edu.sv.panaderia.modelo.dto.response.OfertaProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;
import ues.edu.sv.panaderia.modelo.entity.EscalaPrecio;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.EscalaPrecioRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OfertaCatalogoServiceTest {

    @Mock private ProductoRepository productoRepository;
    @Mock private ComboDetalleRepository comboDetalleRepository;
    @Mock private EscalaPrecioRepository escalaPrecioRepository;
    @Mock private MotorPromocionesService motor;
    @Mock private InventarioSucursalService inventarioSucursalService;

    private final Producto pan = Producto.builder().id(1).nombre("Pan").precio(new BigDecimal("1.00")).build();
    private final Producto cafe = Producto.builder().id(2).nombre("Café").precio(new BigDecimal("2.00")).build();
    private final Producto agua = Producto.builder().id(3).nombre("Agua").precio(new BigDecimal("0.75")).build();
    private final Combo desayuno = Combo.builder().id(9).nombre("Desayuno").precio(new BigDecimal("2.50")).build();

    private OfertaCatalogoService service() {
        Clock reloj = Clock.fixed(Instant.parse("2026-10-10T15:00:00Z"), RelojConfig.ZONA_ESTABLECIMIENTO);
        return new OfertaCatalogoService(productoRepository, comboDetalleRepository,
                escalaPrecioRepository, motor, inventarioSucursalService, reloj);
    }

    @Test
    @DisplayName("HU-30: señala descuento con precio original y rebajado, escala y combo; omite productos sin oferta")
    void ofertas() {
        OfertaCatalogoService service = service();

        when(inventarioSucursalService.existenciasProductos())
                .thenReturn(Map.of(1, new BigDecimal("10"), 2, new BigDecimal("4")));
        when(productoRepository.findByActivoTrue()).thenReturn(List.of(pan, cafe, agua));
        when(motor.reglasVigentes()).thenReturn(new MotorPromocionesService.Reglas(
                List.of(new MotorPromocionesService.ReglaPromocion(5, "PORCENTAJE", new BigDecimal("20"),
                        LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), 0, Set.of(1))),
                List.of(), List.of()));
        when(comboDetalleRepository.findByComboActivoTrue()).thenReturn(List.of(
                ComboDetalle.builder().combo(desayuno).producto(pan).cantidad(1).build(),
                ComboDetalle.builder().combo(desayuno).producto(cafe).cantidad(1).build()));
        when(escalaPrecioRepository.findByActivoTrue()).thenReturn(List.of(
                EscalaPrecio.builder().id(4).producto(cafe).cantidadMinima(6).precioUnitario(new BigDecimal("1.70")).build()));

        List<OfertaProductoResponse> ofertas = service.ofertas();

        assertEquals(2, ofertas.size());
        OfertaProductoResponse delPan = ofertas.get(0);
        assertEquals(new BigDecimal("0.80"), delPan.getPrecioOferta());
        assertEquals("DESCUENTO", delPan.getOfertas().get(0).getTipo());
        assertEquals("COMBO", delPan.getOfertas().get(1).getTipo());

        OfertaProductoResponse delCafe = ofertas.get(1);
        assertNull(delCafe.getPrecioOferta());
        assertEquals("ESCALA", delCafe.getOfertas().get(0).getTipo());
        assertEquals("COMBO", delCafe.getOfertas().get(1).getTipo());
    }

    @Test
    @DisplayName("HU-30: un combo que no alcanza con la existencia no se anuncia en sus productos")
    void comboAgotadoNoSeAnuncia() {
        OfertaCatalogoService service = service();

        // Hay pan, pero el café se acabó: el desayuno no se puede vender.
        when(inventarioSucursalService.existenciasProductos()).thenReturn(Map.of(1, new BigDecimal("10")));
        when(productoRepository.findByActivoTrue()).thenReturn(List.of(pan, cafe));
        when(motor.reglasVigentes()).thenReturn(MotorPromocionesService.Reglas.vacias());
        when(comboDetalleRepository.findByComboActivoTrue()).thenReturn(List.of(
                ComboDetalle.builder().combo(desayuno).producto(pan).cantidad(1).build(),
                ComboDetalle.builder().combo(desayuno).producto(cafe).cantidad(1).build()));
        when(escalaPrecioRepository.findByActivoTrue()).thenReturn(List.of(
                EscalaPrecio.builder().id(4).producto(cafe).cantidadMinima(6).precioUnitario(new BigDecimal("1.70")).build()));

        List<OfertaProductoResponse> ofertas = service.ofertas();

        // El pan solo tenia el combo: sale de la lista. Al café le queda la escala, sin «Combo».
        assertEquals(1, ofertas.size());
        assertEquals(2, ofertas.get(0).getProductoId());
        assertEquals(List.of("ESCALA"), ofertas.get(0).getOfertas().stream().map(o -> o.getTipo()).toList());
    }
}
