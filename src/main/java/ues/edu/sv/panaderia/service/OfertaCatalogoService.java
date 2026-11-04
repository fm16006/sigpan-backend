package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.dto.response.LineaCotizadaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.OfertaProductoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.OfertaProductoResponse.Oferta;
import ues.edu.sv.panaderia.modelo.entity.ComboDetalle;
import ues.edu.sv.panaderia.modelo.entity.EscalaPrecio;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.EscalaPrecioRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** HU-30: que oferta tiene cada producto del catalogo, con la misma regla que cobra el motor. */
@Service
@RequiredArgsConstructor
public class OfertaCatalogoService {

    private final ProductoRepository productoRepository;
    private final ComboDetalleRepository comboDetalleRepository;
    private final EscalaPrecioRepository escalaPrecioRepository;
    private final MotorPromocionesService motor;
    private final InventarioSucursalService inventarioSucursalService;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public List<OfertaProductoResponse> ofertas() {

        MotorPromocionesService.Reglas reglas = motor.reglasVigentes();
        LocalDate hoy = LocalDate.now(reloj);

        List<ComboDetalle> detalles = comboDetalleRepository.findByComboActivoTrue();
        Set<Integer> combosAgotados = combosAgotados(detalles);
        Map<Integer, List<ComboDetalle>> combos = detalles.stream()
                .filter(d -> !combosAgotados.contains(d.getCombo().getId()))
                .collect(Collectors.groupingBy(d -> d.getProducto().getId()));
        Map<Integer, List<EscalaPrecio>> escalas = escalaPrecioRepository.findByActivoTrue().stream()
                .collect(Collectors.groupingBy(e -> e.getProducto().getId()));

        List<OfertaProductoResponse> resultado = new ArrayList<>();
        for (Producto producto : productoRepository.findByActivoTrue()) {

            List<Oferta> ofertas = new ArrayList<>();
            LineaCotizadaResponse unidad = MotorPromocionesService.calcular(
                            Map.of(producto.getId(), 1), Map.of(producto.getId(), producto.getPrecio()),
                            producto.getCategoria() == null ? Map.of()
                                    : Map.of(producto.getId(), producto.getCategoria().getId()),
                            reglas, hoy)
                    .getLineas().get(0);

            boolean directo = unidad.getRegla() != null && !unidad.getRegla().startsWith("COMBO:")
                    && !unidad.getRegla().startsWith("ESCALA:");
            if (directo) {
                boolean liquidacion = unidad.getRegla().startsWith("LIQUIDACION:");
                ofertas.add(Oferta.builder()
                        .tipo(liquidacion ? "LIQUIDACION" : "DESCUENTO")
                        .regla(unidad.getRegla())
                        .etiqueta((liquidacion ? "Liquidación: " : "Oferta: ") + "-$" + unidad.getDescuento())
                        .precio(unidad.getTotal())
                        .build());
            }

            escalas.getOrDefault(producto.getId(), List.of()).stream()
                    .min(Comparator.comparing(EscalaPrecio::getCantidadMinima))
                    .ifPresent(e -> ofertas.add(Oferta.builder()
                            .tipo("ESCALA")
                            .regla("ESCALA:" + e.getId())
                            .etiqueta("Desde " + e.getCantidadMinima() + " u. a $" + e.getPrecioUnitario() + " c/u")
                            .precio(e.getPrecioUnitario())
                            .build()));

            combos.getOrDefault(producto.getId(), List.of()).stream()
                    .map(ComboDetalle::getCombo)
                    .distinct()
                    .forEach(c -> ofertas.add(Oferta.builder()
                            .tipo("COMBO")
                            .regla("COMBO:" + c.getId())
                            .etiqueta("En combo " + c.getNombre() + " a $" + c.getPrecio())
                            .precio(c.getPrecio())
                            .build()));

            if (!ofertas.isEmpty()) {
                resultado.add(OfertaProductoResponse.builder()
                        .productoId(producto.getId())
                        .precioOriginal(producto.getPrecio())
                        .precioOferta(directo ? unidad.getTotal() : null)
                        .ofertas(ofertas)
                        .build());
            }
        }
        return resultado;
    }

    /**
     * Combos que no alcanzan ni una vez con la existencia, con la misma cuenta que el punto de venta
     * ({@link ComboService#alcanzan}): no se anuncia en sus productos un combo que no se puede vender.
     */
    private Set<Integer> combosAgotados(List<ComboDetalle> detalles) {

        if (detalles.isEmpty()) {
            return Set.of();
        }
        Map<Integer, BigDecimal> existencias = inventarioSucursalService.existenciasProductos();
        return detalles.stream()
                .filter(d -> d.getCantidad() != null && d.getCantidad() > 0
                        && ComboService.alcanzan(existencias.get(d.getProducto().getId()), d.getCantidad()) <= 0)
                .map(d -> d.getCombo().getId())
                .collect(Collectors.toSet());
    }
}
