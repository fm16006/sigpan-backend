package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.VentaRequest;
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
import java.util.Set;

@Service
@RequiredArgsConstructor
public class VentaService {

    public static final String TIPO_MOSTRADOR = "MOSTRADOR";
    public static final String TIPO_EN_LINEA = "EN_LINEA";
    public static final Set<String> ESTADOS_PEDIDO =
            Set.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO", "CANCELADO");

    private final VentaRepository ventaRepository;
    private final UsuarioRepository usuarioRepository;
    private final VentaMapper ventaMapper;
    private final VentaDetalleRepository ventaDetalleRepository;
    private final VentaDetalleMapper ventaDetalleMapper;
    private final ProductoRepository productoRepository;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public VentaResponse crear(VentaRequest request) throws JsonProcessingException {

        Usuario usuario = null;

        if (request.getUsuarioId() != null) {
            usuario = usuarioRepository.findById(request.getUsuarioId())
                    .orElseThrow(() ->
                            new RuntimeException("El usuario no existe"));
        }

        Venta venta = ventaMapper.toEntity(request, usuario);

        venta = ventaRepository.save(venta);
        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha registrado una nueva venta",
                objectMapper.writeValueAsString(ventaMapper.toResponse(venta)));
        return ventaMapper.toResponse(venta);
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listar() {

        return ventaRepository.findAll()
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VentaResponse buscarPorId(Integer id) {

        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("La venta no existe"));

        return ventaMapper.toResponse(venta);
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorUsuario(Integer usuarioId) {

        return ventaRepository.findByUsuarioId(usuarioId)
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorTipo(String tipo) {

        return ventaRepository.findByTipo(tipo)
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorEstado(String estado) {

        return ventaRepository.findByEstado(estado)
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional
    public VentaResponse cambiarEstado(
            Integer id,
            String estado
    ) throws JsonProcessingException {

        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("La venta no existe"));

        venta.setEstado(estado);

        venta = ventaRepository.save(venta);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha actualizado el estado de venta " ,
                objectMapper.writeValueAsString(ventaMapper.toResponse(venta)));
        return ventaMapper.toResponse(venta);
    }

    @Transactional
    public VentaResponse registrarPedido(RegistroVentaRequest request, Integer usuarioId) {

        return registrar(request, usuarioId, TIPO_EN_LINEA, "PENDIENTE");
    }

    @Transactional
    public VentaResponse registrarMostrador(RegistroVentaRequest request, Integer usuarioId) {

        return registrar(request, usuarioId, TIPO_MOSTRADOR, "COMPLETADA");
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> misPedidos(Integer usuarioId) {

        return ventaRepository.findByUsuarioIdOrderByFechaDesc(usuarioId)
                .stream()
                .map(this::conDetalles)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> pedidosEnLinea() {

        return ventaRepository.findByTipoOrderByFechaDesc(TIPO_EN_LINEA)
                .stream()
                .map(this::conDetalles)
                .toList();
    }

    @Transactional
    public VentaResponse cambiarEstadoPedido(Integer id, String estado) throws JsonProcessingException {

        if (!ESTADOS_PEDIDO.contains(estado)) {
            throw new SolicitudInvalidaException("Estado no valido: " + estado);
        }

        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La venta no existe."));

        venta.setEstado(estado);
        logService.guardar(TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha actualizado el estado de venta " ,
                objectMapper.writeValueAsString(ventaMapper.toResponse(venta)));
        return conDetalles(venta);
    }

    @Transactional(readOnly = true)
    public CorteCajaResponse corte(LocalDate fecha, Integer usuarioId) {

        var desde = fecha.atStartOfDay();
        var hasta = fecha.plusDays(1).atStartOfDay();

        List<Venta> ventas = usuarioId == null
                ? ventaRepository.findByTipoAndFechaBetweenOrderByFechaDesc(TIPO_MOSTRADOR, desde, hasta)
                : ventaRepository.findByTipoAndUsuarioIdAndFechaBetweenOrderByFechaDesc(
                        TIPO_MOSTRADOR, usuarioId, desde, hasta);

        List<VentaResponse> detalle = ventas.stream().map(this::conDetalles).toList();

        int productos = detalle.stream()
                .flatMap(venta -> venta.getDetalles().stream())
                .mapToInt(linea -> linea.getCantidad())
                .sum();

        BigDecimal total = ventas.stream()
                .map(Venta::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return CorteCajaResponse.builder()
                .fecha(fecha)
                .cantidadVentas(ventas.size())
                .productosVendidos(productos)
                .total(total)
                .ventas(detalle)
                .build();
    }

    private VentaResponse registrar(
            RegistroVentaRequest request,
            Integer usuarioId,
            String tipo,
            String estado
    ) {

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));

        Venta venta = ventaRepository.save(Venta.builder()
                .usuario(usuario)
                .tipo(tipo)
                .estado(estado)
                .build());

        List<VentaDetalle> detalles = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        for (LineaVentaRequest linea : request.getLineas()) {

            Producto producto = productoRepository.findById(linea.getProductoId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "El producto " + linea.getProductoId() + " no existe."));

            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new SolicitudInvalidaException(
                        "El producto '" + producto.getNombre() + "' no esta disponible.");
            }

            BigDecimal importe = producto.getPrecio()
                    .multiply(BigDecimal.valueOf(linea.getCantidad()));

            detalles.add(VentaDetalle.builder()
                    .venta(venta)
                    .producto(producto)
                    .cantidad(linea.getCantidad())
                    .precio(producto.getPrecio())
                    .descuento(BigDecimal.ZERO)
                    .subtotal(importe)
                    .build());

            subtotal = subtotal.add(importe);
        }

        ventaDetalleRepository.saveAll(detalles);

        venta.setSubtotal(subtotal);
        venta.setDescuento(BigDecimal.ZERO);
        venta.setTotal(subtotal);

        return ventaMapper.toResponse(venta, detalles.stream()
                .map(ventaDetalleMapper::toResponse)
                .toList());
    }

    private VentaResponse conDetalles(Venta venta) {

        return ventaMapper.toResponse(venta, ventaDetalleRepository.findByVentaId(venta.getId())
                .stream()
                .map(ventaDetalleMapper::toResponse)
                .toList());
    }
}
