package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.EstadosPedido;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.excepcion.ExistenciaInsuficienteException;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.excepcion.TotalCambioException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CorteCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LineaCotizadaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MasVendidoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.modelo.entity.Caja;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.PedidoEstado;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Sucursal;
import ues.edu.sv.panaderia.modelo.entity.TurnoCaja;
import ues.edu.sv.panaderia.modelo.entity.Usuario;
import ues.edu.sv.panaderia.modelo.entity.Venta;
import ues.edu.sv.panaderia.modelo.entity.VentaDetalle;
import ues.edu.sv.panaderia.modelo.mapper.PedidoEstadoMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaDetalleMapper;
import ues.edu.sv.panaderia.modelo.mapper.VentaMapper;
import ues.edu.sv.panaderia.repository.PedidoEstadoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.TurnoCajaRepository;
import ues.edu.sv.panaderia.repository.UsuarioRepository;
import ues.edu.sv.panaderia.repository.VentaDetalleRepository;
import ues.edu.sv.panaderia.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VentaService {

    public static final String TIPO_MOSTRADOR = "MOSTRADOR";
    public static final String TIPO_EN_LINEA = "EN_LINEA";
    public static final String TIPO_ENCARGO = "ENCARGO";
    public static final String COMPLETADA = "COMPLETADA";
    public static final String PENDIENTE = "PENDIENTE";
    public static final String CANCELADO = "CANCELADO";
    public static final String ANULADA = "ANULADA";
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
    private final TurnoCajaRepository turnoCajaRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final CalculadoraIva calculadoraIva;
    private final NotificadorPedidos notificador;
    private final PedidoEstadoMapper pedidoEstadoMapper;
    private final Clock reloj;

    /** Pedidos con ciclo de estados: en linea y por encargo. */
    public static boolean esPedido(String tipo) {

        return TIPO_EN_LINEA.equals(tipo) || TIPO_ENCARGO.equals(tipo);
    }

    /** Lineas por producto: el inventario siempre se bloquea en el mismo orden para evitar interbloqueos. */
    static List<VentaDetalle> enOrdenDeBloqueo(List<VentaDetalle> detalles) {

        return detalles.stream().sorted(Comparator.comparing(d -> d.getProducto().getId())).toList();
    }

    /** Cotiza la canasta con el motor de promociones. No registra nada. */
    @Transactional(readOnly = true)
    public CotizacionResponse cotizar(RegistroVentaRequest request) {

        return calculadoraIva.aplicar(motorPromociones.cotizar(request.getLineas()));
    }

    /** HU-34: lo mas vendido en los ultimos dias, para la cuadricula del punto de venta. */
    @Transactional(readOnly = true)
    public List<MasVendidoResponse> masVendidos(int dias, int limite) {

        LocalDateTime desde = LocalDate.now(reloj).minusDays(Math.max(1, dias)).atStartOfDay();
        return ventaDetalleRepository.masVendidos(desde, Math.min(Math.max(1, limite), 50)).stream()
                .map(f -> new MasVendidoResponse(((Number) f[0]).intValue(), (String) f[1], ((Number) f[2]).intValue()))
                .toList();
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
    public List<String> listarTipos() {

        return ventaRepository.findTipos();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorEstado(String estado) {

        return ventaRepository.findByEstado(estado)
                .stream()
                .map(ventaMapper::toResponse)
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public VentaResponse registrarPedido(RegistroVentaRequest request, Integer usuarioId)
            throws JsonProcessingException {

        return registrar(request, usuarioId, TIPO_EN_LINEA, PENDIENTE, usuarioId);
    }

    /** HU-55: encargo tomado por el personal a nombre de un cliente; el historial guarda quien lo tomo. */
    @Transactional(rollbackFor = Exception.class)
    public VentaResponse registrarEncargo(RegistroVentaRequest request, Integer clienteId, Integer empleadoId)
            throws JsonProcessingException {

        Usuario cliente = usuarioRepository.findById(clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El cliente no existe."));
        if (!Boolean.TRUE.equals(cliente.getActivo()) || cliente.getRol() == null
                || !Roles.CLIENTE.equals(cliente.getRol().getNombre())) {
            throw new SolicitudInvalidaException("El encargo debe ser para un cliente activo.");
        }
        return registrar(request, clienteId, TIPO_ENCARGO, PENDIENTE, empleadoId);
    }

    @Transactional(rollbackFor = Exception.class)
    public VentaResponse registrarMostrador(RegistroVentaRequest request, Integer usuarioId)
            throws JsonProcessingException {

        return registrar(request, usuarioId, TIPO_MOSTRADOR, COMPLETADA, usuarioId);
    }

    /** HU-68: ventas de un turno de caja con sus lineas, tambien las anuladas, de la mas reciente a la mas antigua. */
    @Transactional(readOnly = true)
    public List<VentaResponse> ventasDeTurno(Integer turnoId) {

        return ventaRepository.findByTurnoIdOrderByFechaDesc(turnoId).stream().map(this::conDetalles).toList();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> misPedidos(Integer usuarioId) {

        return ventaRepository.findByUsuarioIdOrderByFechaDesc(usuarioId)
                .stream()
                .map(this::conHistorial)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> pedidosEnLinea() {

        return pedidosEnLinea(false);
    }

    /**
     * Cola de despacho. Con {@code enCurso} deja fuera los entregados y cancelados (DEF-19): la cola no carga toda la
     * historia; el historico se consulta en HU-69.
     */
    @Transactional(readOnly = true)
    public List<VentaResponse> pedidosEnLinea(boolean enCurso) {

        List<String> tipos = List.of(TIPO_EN_LINEA, TIPO_ENCARGO);
        return (enCurso
                ? ventaRepository.findByTipoInAndEstadoNotInOrderByFechaDesc(tipos, List.of(EstadosPedido.ENTREGADO, CANCELADO))
                : ventaRepository.findByTiposOrderByFechaDesc(tipos))
                .stream()
                .map(this::conHistorial)
                .toList();
    }

    /** HU-42: consulta publica con el numero de pedido y el correo de la cuenta. */
    @Transactional(readOnly = true)
    public VentaResponse seguimiento(Integer numero, String correo) {

        Venta venta = ventaRepository.findById(numero)
                .filter(v -> esPedido(v.getTipo()))
                .filter(v -> v.getUsuario() != null && correo != null
                        && v.getUsuario().getEmail().equalsIgnoreCase(correo.trim()))
                .orElseThrow(() -> new RecursoNoEncontradoException("No encontramos un pedido con esos datos."));

        VentaResponse response = conHistorial(venta);
        response.getHistorial().forEach(h -> h.setUsuario(null));
        response.getDetalles().forEach(d -> d.setReglaAplicada(null));
        return response;
    }

    @Transactional(rollbackFor = Exception.class)
    public VentaResponse cambiarEstadoPedido(Integer id, String estado) throws JsonProcessingException {

        return cambiarEstadoPedido(id, estado, null);
    }

    /** HU-52: venta o pedido por numero, con su historial. */
    @Transactional(readOnly = true)
    public VentaResponse consultar(Integer id) {

        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No hay una venta con el número " + id + "."));
        VentaResponse response = conHistorial(venta);
        // HU-69: quien anulo y quien autorizo, por nombre.
        response.setAnuladaPor(nombreDe(venta.getAnuladaPor()));
        response.setAutorizadaPor(nombreDe(venta.getAutorizadaPor()));
        return response;
    }

    private String nombreDe(Integer usuarioId) {

        return usuarioId == null ? null : usuarioRepository.findById(usuarioId).map(Usuario::getNombre).orElse(null);
    }

    /** HU-41: un gesto lleva el pedido a su siguiente estado. */
    @Transactional(rollbackFor = Exception.class)
    public VentaResponse avanzarPedido(Integer id, Integer usuarioId) throws JsonProcessingException {

        Venta venta = pedido(id);
        String siguiente = EstadosPedido.siguiente(venta);
        if (siguiente == null) {
            throw new ConflictoException("El pedido ya no avanza: está " + EstadosPedido.etiqueta(venta.getEstado()) + ".");
        }
        return cambiar(venta, siguiente, usuarioId);
    }

    @Transactional(rollbackFor = Exception.class)
    public VentaResponse cambiarEstadoPedido(Integer id, String estado, Integer usuarioId)
            throws JsonProcessingException {

        if (estado == null || !EstadosPedido.TODOS.contains(estado)) {
            throw new SolicitudInvalidaException("Estado no válido: " + estado);
        }
        return cambiar(pedido(id), estado, usuarioId);
    }

    private Venta pedido(Integer id) {

        // Con bloqueo: dos cambios simultaneos no pueden devolver el inventario dos veces.
        Venta venta = ventaRepository.buscarParaActualizar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La venta no existe."));

        if (!esPedido(venta.getTipo())) {
            throw new ConflictoException("Solo los pedidos en línea o por encargo cambian de estado.");
        }
        return venta;
    }

    private VentaResponse cambiar(Venta venta, String estado, Integer usuarioId) throws JsonProcessingException {

        if (!EstadosPedido.permitidos(venta).contains(estado)) {
            throw new ConflictoException(
                    "No se puede pasar un pedido de " + venta.getEstado() + " a " + estado + ".");
        }

        if (Boolean.TRUE.equals(venta.getEncargo()) && EstadosPedido.ENTREGA_LISTA.contains(estado)) {
            descontarEncargo(venta);
        }

        if (CANCELADO.equals(estado)) {
            devolverInventario(venta);
            logService.registrarCambio(TipoEvento.ANULACION_VENTA.name(), "se anulo la venta " + venta.getId(),
                    Map.of("estado", venta.getEstado(), "total", venta.getTotal()),
                    Map.of("estado", estado, "total", venta.getTotal()));
        }

        venta.setEstado(estado);
        registrarHistorial(venta, estado, usuarioId);

        logService.guardar(TipoEvento.PEDIDO_ACTUALIZADO.name(),
                "se ha actualizado el estado del pedido " + venta.getId() + " a " + estado,
                objectMapper.writeValueAsString(ventaMapper.paraBitacora(venta)));
        notificador.cambioDeEstado(venta);
        return conHistorial(venta);
    }

    /**
     * Corte de las ventas de mostrador del dia. El administrador ve todas; el cajero, solo las suyas.
     */
    @Transactional(readOnly = true)
    public CorteCajaResponse corte(
            LocalDate fecha,
            Integer sesionUsuarioId,
            boolean esAdmin
    ) {

        var desde = fecha.atStartOfDay();
        var hasta = fecha.plusDays(1).atStartOfDay();

        Integer usuarioId = esAdmin ? null : sesionUsuarioId;

        List<Venta> ventas = ventaRepository
                .findAll(filtro(TIPO_MOSTRADOR, desde, hasta, usuarioId),
                        Sort.by(Sort.Direction.DESC, "fecha"))
                .stream()
                .filter(venta -> !CANCELADO.equals(venta.getEstado()))
                .toList();

        List<VentaResponse> detalle = ventas.stream().map(this::conDetalles).toList();
        // HU-37: las anuladas se listan pero no suman.
        ventas = ventas.stream().filter(v -> !ANULADA.equals(v.getEstado())).toList();

        int productos = detalle.stream()
                .filter(venta -> !ANULADA.equals(venta.getEstado()))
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
                .efectivo(efectivoNeto(ventas))
                .tarjeta(sumar(ventas, Venta::getMontoTarjeta))
                .ventas(detalle)
                .build();
    }

    static BigDecimal efectivoNeto(List<Venta> ventas) {

        return sumar(ventas, Venta::getEfectivoRecibido).subtract(sumar(ventas, Venta::getCambio));
    }

    private static BigDecimal sumar(List<Venta> ventas, Function<Venta, BigDecimal> campo) {

        return ventas.stream()
                .map(campo)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Specification<Venta> filtro(
            String tipo,
            LocalDateTime desde,
            LocalDateTime hasta,
            Integer usuarioId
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
            return cb.and(condiciones.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    /** HU-38: la venta de mostrador va al turno abierto del cajero y a su caja. */
    private TurnoCaja turnoDeMostrador(Integer usuarioId, Integer cajaId) {

        TurnoCaja turno = turnoCajaRepository.findFirstByUsuarioIdAndEstado(usuarioId, TurnoCaja.ABIERTO)
                .orElseThrow(() -> new ConflictoException("Abre un turno de caja antes de vender."));

        if (cajaId != null && !cajaId.equals(turno.getCaja().getId())) {
            throw new SolicitudInvalidaException("Tu turno abierto es de la " + turno.getCaja().getNombre() + ".");
        }
        return turno;
    }

    private VentaResponse registrar(
            RegistroVentaRequest request,
            Integer usuarioId,
            String tipo,
            String estado,
            Integer responsableId
    ) throws JsonProcessingException {

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));

        // La venta queda en la sucursal principal (la unica); los pedidos en linea no usan caja.
        Sucursal sucursal = inventarioSucursalService.principal();
        TurnoCaja turno = TIPO_MOSTRADOR.equals(tipo) ? turnoDeMostrador(usuarioId, request.getCajaId()) : null;
        Caja caja = turno != null ? turno.getCaja() : null;

        Map<Integer, Integer> cantidades = new LinkedHashMap<>();
        for (LineaVentaRequest linea : request.getLineas()) {
            cantidades.merge(linea.getProductoId(), linea.getCantidad(), LineaVentaRequest::sumar);
        }

        Map<Producto, Integer> lineas = new LinkedHashMap<>();
        List<String> faltantes = new ArrayList<>();
        List<ExistenciaInsuficienteException.Faltante> ajustes = new ArrayList<>();

        for (Map.Entry<Integer, Integer> entrada : cantidades.entrySet()) {

            Producto producto = productoRepository.findById(entrada.getKey())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "El producto " + entrada.getKey() + " no existe."));

            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new SolicitudInvalidaException(
                        "El producto '" + producto.getNombre() + "' no está disponible.");
            }

            // Interruptor manual por canal: el pedido en linea usa el de la tienda; lo demas, el del punto de venta.
            if (TIPO_EN_LINEA.equals(tipo)) {
                if (Boolean.FALSE.equals(producto.getDisponibleTienda())) {
                    throw new SolicitudInvalidaException("El producto '" + producto.getNombre()
                            + "' no está habilitado en la tienda en línea.");
                }
            } else if (Boolean.FALSE.equals(producto.getDisponiblePos())) {
                throw new SolicitudInvalidaException("El producto '" + producto.getNombre()
                        + "' no está habilitado en el punto de venta.");
            }

            // HU-55: lo que es por encargo se produce para el pedido; no se valida existencia.
            if (esPorEncargo(tipo, producto)) {
                lineas.put(producto, entrada.getValue());
                continue;
            }

            BigDecimal disponible = inventarioSucursalService.existenciaProducto(producto.getId());

            if (disponible.compareTo(BigDecimal.valueOf(entrada.getValue())) < 0) {
                faltantes.add(producto.getNombre() + " (disponible "
                        + disponible.stripTrailingZeros().toPlainString()
                        + ", solicitado " + entrada.getValue() + ")");
                ajustes.add(new ExistenciaInsuficienteException.Faltante(producto.getId(), producto.getNombre(),
                        entrada.getValue(), Math.max(0, disponible.intValue())));
            }

            lineas.put(producto, entrada.getValue());
        }

        if (!faltantes.isEmpty()) {
            throw new ExistenciaInsuficienteException(
                    "No hay existencia suficiente: " + String.join(", ", faltantes) + ".", ajustes);
        }

        // Se recalcula siempre con la configuracion vigente al confirmar: no se confia en un total cotizado antes.
        CotizacionResponse cotizacion = calculadoraIva.aplicar(motorPromociones.cotizar(request.getLineas()));

        // Nunca se persiste una venta con total negativo (V1 no tiene CHECK y la venta es inmutable despues).
        if (cotizacion.getTotal().signum() < 0) {
            throw new SolicitudInvalidaException("No se puede registrar: el total de la venta no puede ser negativo.");
        }

        if (request.getTotalEsperado() != null && request.getTotalEsperado().compareTo(cotizacion.getTotal()) != 0) {
            throw new TotalCambioException("El total cambió de $" + request.getTotalEsperado().toPlainString()
                    + " a $" + cotizacion.getTotal().toPlainString()
                    + " (cambiaron los precios, las promociones o el IVA). Revisa el total y vuelve a cobrar.");
        }

        Map<Integer, LineaCotizadaResponse> cotizadas = cotizacion.getLineas().stream()
                .collect(Collectors.toMap(LineaCotizadaResponse::getProductoId, Function.identity()));

        Venta.VentaBuilder nueva = Venta.builder()
                .usuario(usuario)
                .sucursal(sucursal)
                .caja(caja)
                .turno(turno)
                .tipo(tipo)
                .estado(estado)
                .aplicaIva(cotizacion.getAplicaIva())
                .ivaIncluido(cotizacion.getIvaIncluido())
                .tasaIvaAplicada(cotizacion.getTasaIva())
                // HU-31: los montos se guardan al insertar; despues la base no deja cambiarlos (V42).
                .subtotal(cotizacion.getSubtotal())
                .descuento(cotizacion.getDescuento())
                .total(cotizacion.getTotal())
                .ventasGravadas(cotizacion.getVentasGravadas())
                .ventasExentas(cotizacion.getVentasExentas())
                .iva(cotizacion.getIva());

        if (TIPO_MOSTRADOR.equals(tipo)) {
            CalculadoraPago.Pago pago = CalculadoraPago.cobrar(request.getMetodoPago(), cotizacion.getTotal(),
                    request.getEfectivoRecibido(), request.getMontoTarjeta());
            nueva.metodoPago(pago.metodo().name())
                    .efectivoRecibido(pago.efectivoRecibido())
                    .montoTarjeta(pago.montoTarjeta())
                    .cambio(pago.cambio());
        } else {
            nueva.metodoPago(CalculadoraPago.metodoPedido(request.getMetodoPago()).name());
            datosDeEntrega(nueva, request);
            validarEncargo(nueva, request, lineas.keySet());
            if (TIPO_ENCARGO.equals(tipo)) {
                nueva.encargo(true);
            }
        }

        DocumentoDte.completar(nueva, request, sucursal, caja, ventaRepository::siguienteCorrelativo);
        nueva.totalLetras(TotalEnLetras.de(cotizacion.getTotal()));

        Venta venta = ventaRepository.save(nueva.build());

        // DD-09: la linea guarda el costo unitario vigente en este momento (el de la salida de inventario).
        // El encargo sale del inventario cuando su produccion queda lista (HU-55).
        Map<Integer, BigDecimal> costos = new HashMap<>();
        List<Producto> enOrden = lineas.keySet().stream().sorted(Comparator.comparing(Producto::getId)).toList();
        for (Producto producto : enOrden) {
            if (!esPorEncargo(tipo, producto)) {
                costos.put(producto.getId(), moverInventario(producto, TipoMoviento.SALIDA,
                        lineas.get(producto), "Venta #" + venta.getId()));
            }
        }

        List<VentaDetalle> detalles = new ArrayList<>();

        for (Map.Entry<Producto, Integer> linea : lineas.entrySet()) {

            Producto producto = linea.getKey();
            LineaCotizadaResponse cotizada = cotizadas.get(producto.getId());

            detalles.add(VentaDetalle.builder()
                    .venta(venta)
                    .producto(producto)
                    .cantidad(linea.getValue())
                    .precio(producto.getPrecio())
                    .descuento(cotizada.getDescuento())
                    .reglaAplicada(cotizada.getRegla())
                    .costoUnitario(costos.get(producto.getId()))
                    .subtotal(cotizada.getSubtotal())
                    .exento(Boolean.TRUE.equals(cotizada.getExento()))
                    // HU-36: campos DTE de la linea; van en el INSERT porque el trigger de V33/V43 no deja cambiarlos.
                    .tipoItem(DocumentoDte.TIPO_ITEM_BIEN)
                    .uniMedida(DocumentoDte.unidadDeMedida(producto.getUnidadVenta()))
                    .build());
        }

        ventaDetalleRepository.saveAll(detalles);

        if (esPedido(tipo)) {
            registrarHistorial(venta, estado, responsableId);
            notificador.pedidoRecibido(venta);
        }

        logService.guardar(
                esPedido(tipo) ? TipoEvento.PETICION_PEDIDO.name() : TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha registrado la venta " + venta.getId(),
                objectMapper.writeValueAsString(ventaMapper.paraBitacora(venta)));

        return ventaMapper.toResponse(venta, detalles.stream()
                .map(ventaDetalleMapper::toResponse)
                .toList());
    }

    private static boolean esPorEncargo(String tipo, Producto producto) {

        return TIPO_ENCARGO.equals(tipo) || (TIPO_EN_LINEA.equals(tipo) && producto.porEncargo());
    }

    /** HU-55: minimo de anticipacion y fecha obligatoria cuando el pedido lleva algo por encargo. */
    private void validarEncargo(Venta.VentaBuilder nueva, RegistroVentaRequest request, java.util.Set<Producto> productos) {

        int horas = productos.stream().filter(Producto::porEncargo)
                .mapToInt(Producto::getAnticipacionHoras).max().orElse(0);
        if (horas == 0) {
            return;
        }
        LocalDateTime minima = LocalDateTime.now(reloj).plusHours(horas);
        if (request.getFechaProgramada() == null || request.getFechaProgramada().isBefore(minima)) {
            String nombres = productos.stream().filter(Producto::porEncargo).map(Producto::getNombre)
                    .collect(Collectors.joining(", "));
            throw new SolicitudInvalidaException(nombres + " se encarga con al menos " + horas
                    + " horas de anticipación: elegí una fecha desde el "
                    + minima.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) + ".");
        }
        nueva.encargo(true);
    }

    /** HU-55: al quedar listo, lo encargado sale del inventario (lo dejo la produccion especial). */
    private void descontarEncargo(Venta venta) throws JsonProcessingException {

        for (VentaDetalle detalle : enOrdenDeBloqueo(ventaDetalleRepository.findByVentaId(venta.getId()))) {
            if (detalle.getCostoUnitario() != null) {
                continue;
            }
            BigDecimal disponible = inventarioSucursalService.existenciaProducto(detalle.getProducto().getId());
            if (disponible.compareTo(BigDecimal.valueOf(detalle.getCantidad())) < 0) {
                throw new ConflictoException("Registra la producción de " + detalle.getProducto().getNombre()
                        + " antes de marcar listo el encargo (hay " + disponible.stripTrailingZeros().toPlainString()
                        + ", se necesitan " + detalle.getCantidad() + ").");
            }
            detalle.setCostoUnitario(moverInventario(detalle.getProducto(), TipoMoviento.SALIDA,
                    detalle.getCantidad(), "Encargo #" + venta.getId()));
            ventaDetalleRepository.save(detalle);
        }
    }

    private void devolverInventario(Venta venta) throws JsonProcessingException {

        for (VentaDetalle detalle : enOrdenDeBloqueo(ventaDetalleRepository.findByVentaId(venta.getId()))) {
            // Sin costo, el encargo aun no salio del inventario. Los ENCARGO antiguos pueden no tener la marca.
            if ((Boolean.TRUE.equals(venta.getEncargo()) || TIPO_ENCARGO.equals(venta.getTipo()))
                    && detalle.getCostoUnitario() == null) {
                continue;
            }
            moverInventario(detalle.getProducto(), TipoMoviento.ENTRADA,
                    detalle.getCantidad(), "Cancelacion del pedido #" + venta.getId());
        }
    }

    /** Mueve el inventario y devuelve el costo unitario vigente (promedio) antes del movimiento. */
    private BigDecimal moverInventario(
            Producto producto,
            TipoMoviento tipo,
            Integer cantidad,
            String motivo
    ) throws JsonProcessingException {

        InventarioProducto inventario = inventarioSucursalService.productoEn(producto);

        MovimientoProductoRequest movimiento = new MovimientoProductoRequest();
        movimiento.setInventarioId(inventario.getId());
        movimiento.setTipo(tipo.name());
        movimiento.setCantidad(BigDecimal.valueOf(cantidad));
        movimiento.setMotivo(motivo);
        BigDecimal costoVigente = movimientoInventarioService.costoVigenteProducto(inventario.getId());
        if (tipo == TipoMoviento.ENTRADA) {
            movimiento.setCostoInicial(costoVigente);
        }
        try {
            movimientoInventarioService.crear(movimiento);
        } catch (SolicitudInvalidaException e) {
            if (tipo != TipoMoviento.SALIDA) {
                throw e;
            }
            // Otro pedido se llevo la existencia entre la comprobacion de registrar() y el bloqueo de la fila:
            // misma respuesta (400 EXISTENCIA_INSUFICIENTE, con lo disponible) que si se hubiera detectado antes.
            BigDecimal disponible = inventario.getCantidad();
            throw new ExistenciaInsuficienteException("No hay existencia suficiente: " + producto.getNombre()
                    + " (disponible " + disponible.stripTrailingZeros().toPlainString()
                    + ", solicitado " + cantidad + ").",
                    List.of(new ExistenciaInsuficienteException.Faltante(producto.getId(), producto.getNombre(),
                            cantidad, Math.max(0, disponible.intValue()))));
        }
        return costoVigente;
    }

    /** HU-39: retiro o entrega, con fecha y hora. */
    private void datosDeEntrega(Venta.VentaBuilder nueva, RegistroVentaRequest request) {

        String modalidad = request.getModalidad() == null || request.getModalidad().isBlank()
                ? EstadosPedido.RETIRO : request.getModalidad().trim().toUpperCase();
        if (!EstadosPedido.RETIRO.equals(modalidad) && !EstadosPedido.ENTREGA.equals(modalidad)) {
            throw new SolicitudInvalidaException("Elige retiro en tienda o entrega a domicilio.");
        }

        String direccion = request.getDireccionEntrega() == null ? null : request.getDireccionEntrega().trim();
        if (EstadosPedido.ENTREGA.equals(modalidad) && (direccion == null || direccion.isEmpty())) {
            throw new SolicitudInvalidaException("La entrega a domicilio necesita una dirección.");
        }

        LocalDateTime programada = request.getFechaProgramada();
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (programada != null && (programada.isBefore(ahora.minusMinutes(5)) || programada.isAfter(ahora.plusDays(30)))) {
            throw new SolicitudInvalidaException("La fecha de retiro o entrega debe estar entre hoy y los próximos 30 días.");
        }

        nueva.modalidad(modalidad)
                .fechaProgramada(programada)
                .direccionEntrega(EstadosPedido.ENTREGA.equals(modalidad) ? direccion : null)
                .telefonoContacto(request.getTelefonoContacto());
    }

    private void registrarHistorial(Venta venta, String estado, Integer usuarioId) {

        pedidoEstadoRepository.save(PedidoEstado.builder()
                .venta(venta)
                .estado(estado)
                .fecha(LocalDateTime.now(reloj))
                .usuario(usuarioId == null ? null : usuarioRepository.getReferenceById(usuarioId))
                .build());
    }

    private VentaResponse conHistorial(Venta venta) {

        VentaResponse response = conDetalles(venta);
        if (esPedido(venta.getTipo())) {
            response.setHistorial(pedidoEstadoRepository.findByVentaIdOrderByFechaAscIdAsc(venta.getId())
                    .stream()
                    .map(pedidoEstadoMapper::toResponse)
                    .toList());
        }
        return response;
    }

    private VentaResponse conDetalles(Venta venta) {

        return ventaMapper.toResponse(venta, ventaDetalleRepository.findByVentaId(venta.getId())
                .stream()
                .map(ventaDetalleMapper::toResponse)
                .toList());
    }
}
