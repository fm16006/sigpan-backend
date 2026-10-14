package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CorteCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    @Mock
    private VentaRepository ventaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private VentaDetalleRepository ventaDetalleRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private LogService logService;

    private VentaService service;

    private final Usuario cliente = Usuario.builder().id(7).nombre("Ana").build();

    @BeforeEach
    void preparar() {
        service = new VentaService(ventaRepository, usuarioRepository, new VentaMapper(),
                ventaDetalleRepository, new VentaDetalleMapper(), productoRepository,
                logService, new ObjectMapper().findAndRegisterModules());

        lenient().when(usuarioRepository.findById(7)).thenReturn(Optional.of(cliente));
        lenient().when(ventaRepository.save(any(Venta.class))).thenAnswer(invocacion -> {
            Venta venta = invocacion.getArgument(0);
            venta.setId(100);
            return venta;
        });
    }

    private Producto producto(int id, String precio, boolean activo) {
        return Producto.builder().id(id).nombre("Producto " + id)
                .precio(new BigDecimal(precio)).activo(activo).build();
    }

    private RegistroVentaRequest lineas(int... productoYCantidad) {
        List<LineaVentaRequest> lista = new ArrayList<>();
        for (int i = 0; i < productoYCantidad.length; i += 2) {
            lista.add(new LineaVentaRequest(productoYCantidad[i], productoYCantidad[i + 1]));
        }
        return new RegistroVentaRequest(lista);
    }

    @Test
    @DisplayName("el pedido suma las lineas con el precio vigente del producto")
    void pedidoCalculaTotal() {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "0.25", true)));
        when(productoRepository.findById(2)).thenReturn(Optional.of(producto(2, "12.50", true)));

        VentaResponse venta = service.registrarPedido(lineas(1, 4, 2, 1), 7);

        assertEquals(0, new BigDecimal("13.50").compareTo(venta.getTotal()));
        assertEquals(VentaService.TIPO_EN_LINEA, venta.getTipo());
        assertEquals("PENDIENTE", venta.getEstado());
        assertEquals(7, venta.getUsuarioId());
        assertEquals(2, venta.getDetalles().size());
        assertEquals(0, new BigDecimal("1.00").compareTo(venta.getDetalles().get(0).getSubtotal()));
    }

    @Test
    @DisplayName("la venta de mostrador queda completada y a nombre del cajero")
    void mostradorQuedaCompletada() {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "2.00", true)));

        VentaResponse venta = service.registrarMostrador(lineas(1, 3), 7);

        assertEquals(VentaService.TIPO_MOSTRADOR, venta.getTipo());
        assertEquals("COMPLETADA", venta.getEstado());
        assertEquals(0, new BigDecimal("6.00").compareTo(venta.getTotal()));
    }

    @Test
    @DisplayName("no se puede vender un producto inactivo")
    void rechazaProductoInactivo() {
        when(productoRepository.findById(1)).thenReturn(Optional.of(producto(1, "1.00", false)));

        assertThrows(SolicitudInvalidaException.class,
                () -> service.registrarPedido(lineas(1, 1), 7));
    }

    @Test
    @DisplayName("el estado del pedido solo acepta valores conocidos")
    void rechazaEstadoDesconocido() {
        assertThrows(SolicitudInvalidaException.class,
                () -> service.cambiarEstadoPedido(1, "VOLANDO"));
    }

    @Test
    @DisplayName("el corte suma ventas y productos del cajero en la fecha")
    void corteSumaVentas() {
        Venta primera = Venta.builder().id(1).usuario(cliente).tipo(VentaService.TIPO_MOSTRADOR)
                .total(new BigDecimal("5.00")).build();
        Venta segunda = Venta.builder().id(2).usuario(cliente).tipo(VentaService.TIPO_MOSTRADOR)
                .total(new BigDecimal("2.50")).build();

        when(ventaRepository.findByTipoAndUsuarioIdAndFechaBetweenOrderByFechaDesc(
                eq(VentaService.TIPO_MOSTRADOR), eq(7), any(), any()))
                .thenReturn(List.of(primera, segunda));
        when(ventaDetalleRepository.findByVentaId(anyInt())).thenAnswer(invocacion -> List.of(
                VentaDetalle.builder().id(1).venta(primera).producto(producto(1, "1.00", true))
                        .cantidad(2).precio(BigDecimal.ONE).subtotal(new BigDecimal("2.00")).build()));

        CorteCajaResponse corte = service.corte(LocalDate.of(2026, 10, 10), 7);

        assertEquals(2, corte.getCantidadVentas());
        assertEquals(4, corte.getProductosVendidos());
        assertEquals(0, new BigDecimal("7.50").compareTo(corte.getTotal()));
    }
}
