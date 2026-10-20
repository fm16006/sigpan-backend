package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.excepcion.TotalCambioException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CorteCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LineaCotizadaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.PedidoEstado;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.repository.CajaRepository;
import ues.edu.sv.panaderia.repository.PedidoEstadoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.SucursalRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VentaService {

    public static final String TIPO_MOSTRADOR = "MOSTRADOR";
    public static final String TIPO_EN_LINEA = "EN_LINEA";
    public static final String COMPLETADA = "COMPLETADA";
    public static final String PENDIENTE = "PENDIENTE";
    public static final String CANCELADO = "CANCELADO";
    public static final Set<String> ESTADOS_PEDIDO =
            Set.of(PENDIENTE, "EN_PREPARACION", "LISTO", "ENTREGADO", CANCELADO);

    private static final Map<String, Set<String>> TRANSICIONES_PEDIDO = Map.of(
            PENDIENTE, Set.of("EN_PREPARACION", CANCELADO),
            "EN_PREPARACION", Set.of("LISTO", CANCELADO),
            "LISTO", Set.of("ENTREGADO", CANCELADO),
            "ENTREGADO", Set.of(),
            CANCELADO, Set.of()
    );

    private final VentaRepository ventaRepository;
    private final UsuarioRepository usuarioRepository;
    private final VentaMapper ventaMapper;
    private final VentaDetalleRepository ventaDetalleRepository;
    private final VentaDetalleMapper ventaDetalleMapper;
    private final ProductoRepository productoRepository;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final MovimientoInventarioService movimientoInventarioService;
    private final PedidoEstadoRepository pedidoEstadoRepository;
    private final MotorPromocionesService motorPromociones;
    private final SucursalRepository sucursalRepository;
    private final CajaRepository cajaRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final CalculadoraIva calculadoraIva;

    /** Cotiza la canasta con el motor de promociones. No registra nada. */
    @Transactional(readOnly = true)
    public CotizacionResponse cotizar(RegistroVentaRequest request) {

        return calculadoraIva.aplicar(motorPromociones.cotizar(request.getLineas()));
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listar() {

        return listar(null, null);
    }

    /** Todas las ventas, opcionalmente de una sucursal y/o una caja (la mas reciente primero). */
    @Transactional(readOnly = true)
    public List<VentaResponse> listar(Integer sucursalId, Integer cajaId) {

        if (sucursalId == null && cajaId == null) {
            return ventaRepository.findAll()
                    .stream()
                    .map(ventaMapper::toResponse)
                    .toList();
        }

        validarCajaDeSucursal(sucursalId, cajaId);

        return ventaRepository.findAll(filtro(null, null, null, null, sucursalId, cajaId),
                        Sort.by(Sort.Direction.DESC, "fecha"))
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VentaResponse buscarPorId(Integer id) {

        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNoEncontradoException("La venta no existe"));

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
    public VentaResponse registrarPedido(RegistroVentaRequest request, Integer usuarioId)
            throws JsonProcessingException {

        return registrar(request, usuarioId, TIPO_EN_LINEA, PENDIENTE);
    }

    @Transactional
    public VentaResponse registrarMostrador(RegistroVentaRequest request, Integer usuarioId)
            throws JsonProcessingException {

        return registrar(request, usuarioId, TIPO_MOSTRADOR, COMPLETADA);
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

        if (estado == null || !ESTADOS_PEDIDO.contains(estado)) {
            throw new SolicitudInvalidaException("Estado no valido: " + estado);
        }

        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La venta no existe."));

        if (!TIPO_EN_LINEA.equals(venta.getTipo())) {
            throw new ConflictoException("Solo los pedidos en linea cambian de estado.");
        }

        if (!TRANSICIONES_PEDIDO.getOrDefault(venta.getEstado(), Set.of()).contains(estado)) {
            throw new ConflictoException(
                    "No se puede pasar un pedido de " + venta.getEstado() + " a " + estado + ".");
        }

        if (CANCELADO.equals(estado)) {
            devolverInventario(venta);
            logService.registrarCambio(TipoEvento.ANULACION_VENTA.name(), "se anulo la venta " + venta.getId(),
                    Map.of("estado", venta.getEstado(), "total", venta.getTotal()),
                    Map.of("estado", estado, "total", venta.getTotal()));
        }

        venta.setEstado(estado);
        registrarHistorial(venta, estado);

        logService.guardar(TipoEvento.PEDIDO_ACTUALIZADO.name(),
                "se ha actualizado el estado del pedido " + venta.getId() + " a " + estado,
                objectMapper.writeValueAsString(ventaMapper.toResponse(venta)));
        return conDetalles(venta);
    }

    /**
     * Corte de las ventas de mostrador del dia. El administrador ve todas (o filtra por sucursal/caja);
     * el cajero queda limitado a su sucursal y a sus propias ventas.
     */
    @Transactional(readOnly = true)
    public CorteCajaResponse corte(
            LocalDate fecha,
            Integer sesionUsuarioId,
            boolean esAdmin,
            Integer sucursalId,
            Integer cajaId
    ) {

        var desde = fecha.atStartOfDay();
        var hasta = fecha.plusDays(1).atStartOfDay();

        Integer usuarioId = null;

        if (!esAdmin) {
            Usuario sesion = usuarioRepository.findById(sesionUsuarioId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));

            if (sesion.getSucursal() == null) {
                throw new SolicitudInvalidaException("Tu usuario no tiene una sucursal asignada.");
            }
            if (sucursalId != null && !sucursalId.equals(sesion.getSucursal().getId())) {
                throw new AccesoDenegadoException("Solo podes consultar las ventas de tu sucursal.");
            }

            usuarioId = sesionUsuarioId;
            sucursalId = sesion.getSucursal().getId();
        }

        validarCajaDeSucursal(sucursalId, cajaId);

        List<Venta> ventas = ventaRepository
                .findAll(filtro(TIPO_MOSTRADOR, desde, hasta, usuarioId, sucursalId, cajaId),
                        Sort.by(Sort.Direction.DESC, "fecha"))
                .stream()
                .filter(venta -> !CANCELADO.equals(venta.getEstado()))
                .toList();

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

    private Specification<Venta> filtro(
            String tipo,
            LocalDateTime desde,
            LocalDateTime hasta,
            Integer usuarioId,
            Integer sucursalId,
            Integer cajaId
    ) {

        return (venta, consulta, cb) -> {
            List<jakarta.persistence.criteria.Predicate> condiciones = new ArrayList<>();
            if (tipo != null) {
                condiciones.add(cb.equal(venta.get("tipo"), tipo));
            }
            if (desde != null) {
                condiciones.add(cb.greaterThanOrEqualTo(venta.<LocalDateTime>get("fecha"), desde));
                condiciones.add(cb.lessThan(venta.<LocalDateTime>get("fecha"), hasta));
            }
            if (usuarioId != null) {
                condiciones.add(cb.equal(venta.get("usuario").get("id"), usuarioId));
            }
            if (sucursalId != null) {
                condiciones.add(cb.equal(venta.get("sucursal").get("id"), sucursalId));
            }
            if (cajaId != null) {
                condiciones.add(cb.equal(venta.get("caja").get("id"), cajaId));
            }
            return cb.and(condiciones.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    /** Si se pide una caja junto con una sucursal, la caja debe ser de esa sucursal. */
    private void validarCajaDeSucursal(Integer sucursalId, Integer cajaId) {

        if (cajaId == null) {
            return;
        }

        Caja caja = cajaRepository.findById(cajaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La caja no existe."));

        if (sucursalId != null && !sucursalId.equals(caja.getSucursal().getId())) {
            throw new SolicitudInvalidaException("La caja no pertenece a la sucursal indicada.");
        }
    }

    /** Caja de una venta de mostrador: la pedida (de la sucursal del cajero) o la primera activa. */
    private Caja cajaDeMostrador(Usuario cajero, Integer cajaId) {

        Sucursal sucursal = cajero.getSucursal();

        if (cajaId == null) {
            return cajaRepository.findFirstBySucursalIdAndActivoTrueOrderByIdAsc(sucursal.getId())
                    .orElseThrow(() -> new SolicitudInvalidaException(
                            "La sucursal " + sucursal.getNombre() + " no tiene cajas activas."));
        }

        Caja caja = cajaRepository.findById(cajaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La caja no existe."));

        if (!sucursal.getId().equals(caja.getSucursal().getId())) {
            throw new SolicitudInvalidaException("La caja " + caja.getNombre() + " no es de tu sucursal.");
        }
        if (!Boolean.TRUE.equals(caja.getActivo())) {
            throw new SolicitudInvalidaException("La caja " + caja.getNombre() + " esta desactivada.");
        }
        return caja;
    }

    private VentaResponse registrar(
            RegistroVentaRequest request,
            Integer usuarioId,
            String tipo,
            String estado
    ) throws JsonProcessingException {

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));

        Sucursal sucursal;
        Caja caja = null;

        if (TIPO_MOSTRADOR.equals(tipo)) {
            if (usuario.getSucursal() == null) {
                throw new SolicitudInvalidaException("Tu usuario no tiene una sucursal asignada.");
            }
            sucursal = usuario.getSucursal();
            caja = cajaDeMostrador(usuario, request.getCajaId());
        } else {
            // Los pedidos en linea los atiende la sucursal activa mas antigua (la principal) y no usan caja.
            sucursal = sucursalRepository.findFirstByActivoTrueOrderByIdAsc()
                    .orElseThrow(() -> new SolicitudInvalidaException(
                            "No hay una sucursal activa para atender el pedido."));
        }

        Map<Integer, Integer> cantidades = new LinkedHashMap<>();
        for (LineaVentaRequest linea : request.getLineas()) {
            cantidades.merge(linea.getProductoId(), linea.getCantidad(), Integer::sum);
        }

        Map<Producto, Integer> lineas = new LinkedHashMap<>();
        List<String> faltantes = new ArrayList<>();

        for (Map.Entry<Integer, Integer> entrada : cantidades.entrySet()) {

            Producto producto = productoRepository.findById(entrada.getKey())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "El producto " + entrada.getKey() + " no existe."));

            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new SolicitudInvalidaException(
                        "El producto '" + producto.getNombre() + "' no esta disponible.");
            }

            // Interruptor manual por canal: el mostrador usa el del punto de venta, el pedido el de la tienda.
            if (TIPO_MOSTRADOR.equals(tipo)) {
                if (Boolean.FALSE.equals(producto.getDisponiblePos())) {
                    throw new SolicitudInvalidaException("El producto '" + producto.getNombre()
                            + "' no está habilitado en el punto de venta.");
                }
            } else if (Boolean.FALSE.equals(producto.getDisponibleTienda())) {
                throw new SolicitudInvalidaException("El producto '" + producto.getNombre()
                        + "' no está habilitado en la tienda en línea.");
            }

            // La existencia que cuenta es la de la sucursal que atiende la venta.
            BigDecimal disponible = inventarioSucursalService.existenciaProducto(producto.getId(), sucursal.getId());

            if (disponible.compareTo(BigDecimal.valueOf(entrada.getValue())) < 0) {
                faltantes.add(producto.getNombre() + " (disponible "
                        + disponible.stripTrailingZeros().toPlainString()
                        + ", solicitado " + entrada.getValue() + ")");
            }

            lineas.put(producto, entrada.getValue());
        }

        if (!faltantes.isEmpty()) {
            throw new SolicitudInvalidaException(
                    "No hay existencia suficiente: " + String.join(", ", faltantes) + ".");
        }

        // Se recalcula siempre con la configuracion vigente al confirmar: no se confia en un total cotizado antes.
        CotizacionResponse cotizacion = calculadoraIva.aplicar(motorPromociones.cotizar(request.getLineas()));

        if (request.getTotalEsperado() != null && request.getTotalEsperado().compareTo(cotizacion.getTotal()) != 0) {
            throw new TotalCambioException("El total cambió de $" + request.getTotalEsperado().toPlainString()
                    + " a $" + cotizacion.getTotal().toPlainString()
                    + " (cambiaron los precios, las promociones o el IVA). Revisá el total y volvé a cobrar.");
        }

        Map<Integer, LineaCotizadaResponse> cotizadas = cotizacion.getLineas().stream()
                .collect(Collectors.toMap(LineaCotizadaResponse::getProductoId, Function.identity()));

        Venta venta = ventaRepository.save(Venta.builder()
                .usuario(usuario)
                .sucursal(sucursal)
                .caja(caja)
                .tipo(tipo)
                .estado(estado)
                .aplicaIva(cotizacion.getAplicaIva())
                .ivaIncluido(cotizacion.getIvaIncluido())
                .tasaIvaAplicada(cotizacion.getTasaIva())
                .build());

        List<VentaDetalle> detalles = new ArrayList<>();

        for (Map.Entry<Producto, Integer> linea : lineas.entrySet()) {

            Producto producto = linea.getKey();
            LineaCotizadaResponse cotizada = cotizadas.get(producto.getId());

            // DD-09: la linea guarda el costo unitario vigente en este momento (el de la salida de inventario).
            BigDecimal costoVigente = moverInventario(producto, venta.getSucursal(), TipoMoviento.SALIDA,
                    linea.getValue(), "Venta #" + venta.getId());

            detalles.add(VentaDetalle.builder()
                    .venta(venta)
                    .producto(producto)
                    .cantidad(linea.getValue())
                    .precio(producto.getPrecio())
                    .descuento(cotizada.getDescuento())
                    .reglaAplicada(cotizada.getRegla())
                    .costoUnitario(costoVigente)
                    .subtotal(cotizada.getSubtotal())
                    .exento(Boolean.TRUE.equals(cotizada.getExento()))
                    .build());
        }

        ventaDetalleRepository.saveAll(detalles);

        venta.setSubtotal(cotizacion.getSubtotal());
        venta.setDescuento(cotizacion.getDescuento());
        venta.setTotal(cotizacion.getTotal());
        venta.setVentasGravadas(cotizacion.getVentasGravadas());
        venta.setVentasExentas(cotizacion.getVentasExentas());
        venta.setIva(cotizacion.getIva());

        if (TIPO_EN_LINEA.equals(tipo)) {
            registrarHistorial(venta, estado);
        }

        logService.guardar(
                TIPO_EN_LINEA.equals(tipo) ? TipoEvento.PETICION_PEDIDO.name() : TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha registrado la venta " + venta.getId(),
                objectMapper.writeValueAsString(ventaMapper.toResponse(venta)));

        return ventaMapper.toResponse(venta, detalles.stream()
                .map(ventaDetalleMapper::toResponse)
                .toList());
    }

    private void devolverInventario(Venta venta) throws JsonProcessingException {

        for (VentaDetalle detalle : ventaDetalleRepository.findByVentaId(venta.getId())) {
            // La devolucion vuelve a la sucursal que despacho el pedido.
            moverInventario(detalle.getProducto(), venta.getSucursal(), TipoMoviento.ENTRADA,
                    detalle.getCantidad(), "Cancelacion del pedido #" + venta.getId());
        }
    }

    /** Mueve el inventario de la sucursal y devuelve el costo unitario vigente (promedio) antes del movimiento. */
    private BigDecimal moverInventario(
            Producto producto,
            Sucursal sucursal,
            TipoMoviento tipo,
            Integer cantidad,
            String motivo
    ) throws JsonProcessingException {

        InventarioProducto inventario = inventarioSucursalService.productoEn(producto, sucursal);

        MovimientoProductoRequest movimiento = new MovimientoProductoRequest();
        movimiento.setInventarioId(inventario.getId());
        movimiento.setTipo(tipo.name());
        movimiento.setCantidad(BigDecimal.valueOf(cantidad));
        movimiento.setMotivo(motivo);
        BigDecimal costoVigente = movimientoInventarioService.costoVigenteProducto(inventario.getId());
        if (tipo == TipoMoviento.ENTRADA) {
            movimiento.setCostoInicial(costoVigente);
        }
        movimientoInventarioService.crear(movimiento);
        return costoVigente;
    }

    private void registrarHistorial(Venta venta, String estado) {

        pedidoEstadoRepository.save(PedidoEstado.builder()
                .venta(venta)
                .estado(estado)
                .build());
    }

    private VentaResponse conDetalles(Venta venta) {

        return ventaMapper.toResponse(venta, ventaDetalleRepository.findByVentaId(venta.getId())
                .stream()
                .map(ventaDetalleMapper::toResponse)
                .toList());
    }
}
