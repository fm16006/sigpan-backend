package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.EstadosPedido;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MasVendidoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.SugerenciaProduccionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TableroResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Combo;
import ues.edu.sv.panaderia.modelo.entity.Formula;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.mapper.UsuarioMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.FormulaRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Consultas de ventas: sugerencias del carrito (HU-33), historial de un cliente (HU-52),
 *  sugerencia de produccion (HU-44) y tablero de gerencia (HU-53). */
@Service
@RequiredArgsConstructor
public class ConsultasVentaService {

    private static final int HISTORIAL_MAXIMO = 20;

    private final VentaRepository ventaRepository;
    private final VentaDetalleRepository ventaDetalleRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;
    private final ComboRepository comboRepository;
    private final FormulaRepository formulaRepository;
    private final MotorPromocionesService motorPromociones;
    private final CalculadoraIva calculadoraIva;
    private final InventarioSucursalService inventarioSucursalService;
    private final InventarioInsumosService inventarioInsumosService;
    private final VentaMapper ventaMapper;
    private final VentaDetalleMapper ventaDetalleMapper;
    private final UsuarioMapper usuarioMapper;
    private final Clock reloj;

    /**
     * Cotizacion de la canasta con lo que le falta para el siguiente descuento (HU-32, HU-33). Todo en una
     * transaccion: las reglas vigentes se cargan una sola vez para cotizar y para sugerir, y los nombres de
     * las sugerencias salen de los productos y combos que la cotizacion ya trajo.
     */
    @Transactional(readOnly = true)
    public CotizacionResponse cotizarConSugerencias(List<LineaVentaRequest> lineas) {

        MotorPromocionesService.Reglas reglas = motorPromociones.reglasVigentes();
        CotizacionResponse cotizacion = calculadoraIva.aplicar(motorPromociones.cotizar(lineas, reglas));
        if (lineas == null || lineas.isEmpty()) {
            return cotizacion;
        }
        Map<Integer, Integer> canasta = new LinkedHashMap<>();
        lineas.forEach(l -> canasta.merge(l.getProductoId(), l.getCantidad(), LineaVentaRequest::sumar));
        Map<Integer, String> productos = new java.util.HashMap<>();
        Map<Integer, String> combos = new java.util.HashMap<>();
        Map<Integer, BigDecimal> existencias = new java.util.HashMap<>();
        cotizacion.setSugerencias(SugerenciasCanasta.calcular(canasta, reglas,
                id -> productos.computeIfAbsent(id, k -> productoRepository.findById(k).map(Producto::getNombre).orElse("producto")),
                id -> combos.computeIfAbsent(id, k -> comboRepository.findById(k).map(Combo::getNombre).orElse("del día")),
                id -> existencias.computeIfAbsent(id, inventarioSucursalService::existenciaProducto)));
        return cotizacion;
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> historialCliente(String correo) {

        if (correo == null || correo.isBlank()) {
            throw new SolicitudInvalidaException("Indicá el correo del cliente.");
        }
        var cliente = usuarioRepository.findByEmail(correo.trim().toLowerCase())
                .orElseThrow(() -> new RecursoNoEncontradoException("No hay un cliente con ese correo."));
        return ventaRepository.findByUsuarioIdOrderByFechaDesc(cliente.getId()).stream()
                .limit(HISTORIAL_MAXIMO)
                .map(v -> ventaMapper.toResponse(v, ventaDetalleRepository.findByVentaId(v.getId()).stream()
                        .map(ventaDetalleMapper::toResponse).toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse clienteActivo(String correo) {

        if (correo == null || correo.isBlank()) {
            throw new SolicitudInvalidaException("Indicá el correo del cliente.");
        }
        return usuarioRepository.findByEmail(correo.trim().toLowerCase())
                .filter(u -> Boolean.TRUE.equals(u.getActivo()) && u.getRol() != null
                        && Roles.CLIENTE.equals(u.getRol().getNombre()))
                .map(usuarioMapper::toResponse)
                .orElseThrow(() -> new RecursoNoEncontradoException("No hay un cliente activo con ese correo."));
    }

    @Transactional(readOnly = true)
    public List<SugerenciaProduccionResponse> sugerenciaProduccion(LocalDate fecha) {

        LocalDate dia = fecha == null ? LocalDate.now(reloj) : fecha;
        List<VentaDetalle> lineas = ventaDetalleRepository.lineasDePedidos(
                List.of(EstadosPedido.CONFIRMADO, EstadosPedido.EN_PREPARACION),
                dia.atStartOfDay(), dia.plusDays(1).atStartOfDay());

        Map<Producto, List<VentaDetalle>> porProducto = lineas.stream()
                .collect(Collectors.groupingBy(VentaDetalle::getProducto, LinkedHashMap::new, Collectors.toList()));

        List<SugerenciaProduccionResponse> respuesta = new ArrayList<>();
        porProducto.forEach((producto, detalles) -> {
            int unidades = detalles.stream().mapToInt(VentaDetalle::getCantidad).sum();
            // Lo normal ya salio del inventario al pedir; solo los encargos esperan su produccion.
            int porProducir = detalles.stream().filter(d -> d.getCostoUnitario() == null)
                    .mapToInt(VentaDetalle::getCantidad).sum();
            BigDecimal existencia = inventarioSucursalService.existenciaProducto(producto.getId());
            int sugerido = Math.max(0, porProducir - existencia.intValue());
            Formula formula = formulaRepository.findByProductoId(producto.getId()).orElse(null);
            Integer lotes = formula == null || sugerido == 0 || formula.getCantidadProduccion().signum() <= 0 ? null
                    : BigDecimal.valueOf(sugerido).divide(formula.getCantidadProduccion(), 0, RoundingMode.CEILING).intValue();
            respuesta.add(new SugerenciaProduccionResponse(producto.getId(), producto.getNombre(),
                    (int) detalles.stream().map(d -> d.getVenta().getId()).distinct().count(), unidades, porProducir,
                    existencia, sugerido, formula == null ? null : formula.getId(),
                    formula == null ? null : formula.getCantidadProduccion(), lotes));
        });
        respuesta.sort(Comparator.comparingInt(SugerenciaProduccionResponse::sugerido).reversed()
                .thenComparing(SugerenciaProduccionResponse::producto));
        return respuesta;
    }

    @Transactional
    public TableroResponse tablero() {

        LocalDate hoy = LocalDate.now(reloj);
        List<Venta> ventas = ventaRepository.findByFechaGreaterThanEqual(hoy.atStartOfDay());

        List<Venta> mostrador = ventas.stream()
                .filter(v -> VentaService.TIPO_MOSTRADOR.equals(v.getTipo()) && VentaService.COMPLETADA.equals(v.getEstado()))
                .toList();
        List<Venta> enLinea = ventas.stream()
                .filter(v -> VentaService.esPedido(v.getTipo()) && !VentaService.CANCELADO.equals(v.getEstado()))
                .toList();
        List<TableroResponse.Canal> canales = List.of(
                new TableroResponse.Canal("MOSTRADOR", mostrador.size(), sumar(mostrador)),
                new TableroResponse.Canal("EN_LINEA", enLinea.size(), sumar(enLinea)));

        List<MasVendidoResponse> masVendidos = ventaDetalleRepository.masVendidos(hoy.atStartOfDay(), 5).stream()
                .map(f -> new MasVendidoResponse(((Number) f[0]).intValue(), (String) f[1], ((Number) f[2]).intValue()))
                .toList();

        Map<String, Long> pedidos = new LinkedHashMap<>();
        EstadosPedido.EN_CURSO.forEach(e -> pedidos.put(e, 0L));
        ventaRepository.contarPedidosPorEstado(EstadosPedido.EN_CURSO)
                .forEach(f -> pedidos.put((String) f[0], ((Number) f[1]).longValue()));

        return new TableroResponse(hoy, canales, sumar(mostrador).add(sumar(enLinea)), masVendidos,
                inventarioInsumosService.alertasReorden(), pedidos,
                inventarioInsumosService.porVencer(InventarioInsumosService.DIAS_VENCIMIENTO).size());
    }

    private static BigDecimal sumar(List<Venta> ventas) {
        return ventas.stream().map(Venta::getTotal).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
