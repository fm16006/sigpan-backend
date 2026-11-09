package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.InventarioProducto;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.MovimientoProducto;
import ues.edu.sv.panaderia.modelo.mapper.MovimientoInventarioMapper;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;
import ues.edu.sv.panaderia.repository.MateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MovimientoProductoRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MovimientoInventarioService {

    private static final String ENTRADA = TipoMoviento.ENTRADA.name();
    private static final String SALIDA = TipoMoviento.SALIDA.name();

    private final MovimientoInventarioRepository movimientoRepository;
    private final InventarioMateriaPrimaRepository inventarioRepository;
    private final MovimientoProductoRepository movimientoProductoRepository;
    private final InventarioProductoRepository inventarioProductoRepository;
    private final MovimientoInventarioMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;
    private final InventarioSucursalService inventarioSucursalService;
    private final MateriaPrimaRepository materiaPrimaRepository;
    private final ProductoRepository productoRepository;
    private final LoteService loteService;

    /** HU-14: clases de los movimientos manuales. */
    public static final String MERMA = "MERMA";
    public static final String AJUSTE = "AJUSTE";
    public static final String TOMA_FISICA = "TOMA_FISICA";
    /** HU-21: lo que mueve una orden de produccion y la diferencia contra lo planificado (DD-06). */
    public static final String PRODUCCION = "PRODUCCION";
    public static final String MERMA_PROCESO = "MERMA_PROCESO";

    /**
     * Movimiento automatico (produccion, venta, cancelacion): se registra como
     * REGISTRO_INFORMACION.
     */
    @Transactional(rollbackFor = Exception.class)
    public MovimientoInventarioResponse crear(
            MovimientoInventarioRequest request
    ) throws JsonProcessingException {

        return crearInsumo(request, false);
    }

    /**
     * Ajuste manual de inventario de materia prima (endpoint de movimientos).
     * Se registra en la bitacora como AJUSTE_INVENTARIO con el saldo anterior y el posterior.
     */
    @Transactional(rollbackFor = Exception.class)
    public MovimientoInventarioResponse registrarAjuste(
            MovimientoInventarioRequest request
    ) throws JsonProcessingException {

        return crearInsumo(request, true);
    }

    private MovimientoInventarioResponse crearInsumo(
            MovimientoInventarioRequest request,
            boolean ajuste
    ) throws JsonProcessingException {

        validar(request.getInventarioId() != null || request.getMateriaPrimaId() != null,
                request.getTipo(), request.getCantidad(), request.getCostoInicial());

        if (ajuste) {
            validarManual(request);
        } else if (ENTRADA.equals(request.getTipo())
                && (request.getDocumento() == null || request.getDocumento().isBlank())) {
            throw new SolicitudInvalidaException("El número de documento es obligatorio para una entrada");
        }

        InventarioMateriaPrima inventario = inventarioDeMateria(request);
        entityManager.flush();
        bloquearYActualizar(inventario);

        String nombre = inventario.getMateriaPrima().getNombre();
        BigDecimal saldoAnterior = inventario.getCantidad();

        inventario.setCantidad(nuevoSaldo(
                saldoAnterior, request.getTipo(), request.getCantidad(), nombre));
        inventario.setFechaActualizacion(LocalDateTime.now());

        MovimientoInventario movimiento = mapper.toEntity(request, inventario);

        BigDecimal costoVigente = movimientoRepository
                .findLastMovimientoByInventarioId(inventario.getId(), PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .map(MovimientoInventario::getCostoFinal)
                .orElse(BigDecimal.ZERO);

        if (ENTRADA.equals(request.getTipo())) {
            movimiento.setCostoFinal(costoPromedio(
                    saldoAnterior, costoVigente, request.getCantidad(), request.getCostoInicial()));
        } else {
            movimiento.setCostoInicial(costoVigente);
            movimiento.setCostoFinal(costoVigente);
        }

        MateriaPrima materia = inventario.getMateriaPrima();
        movimiento.setLotes(ENTRADA.equals(request.getTipo())
                ? loteService.entrada(materia, request.getCantidad(), request.getLote(),
                        request.getFechaVencimiento(), request.getCompraDetalleId())
                : loteService.salida(materia, request.getCantidad()));

        movimientoRepository.save(movimiento);
        inventarioRepository.save(inventario);

        if (ajuste) {
            logService.registrarCambio(TipoEvento.AJUSTE_INVENTARIO.name()
                    , ("MERMA".equals(movimiento.getClase()) ? "merma" : "ajuste manual")
                            + " (" + movimiento.getTipo() + ") de " + nombre
                    , saldoAnterior
                    , inventario.getCantidad()
            );
        } else {
            logService.guardar(TipoEvento.REGISTRO_INFORMACION.name()
                    , "se ha hecho " + movimiento.getTipo() + " para " + nombre
                    , objectMapper.writeValueAsString(mapper.toResponse(movimiento))
            );
        }
        return mapper.toResponse(movimiento);
    }

    @Transactional(readOnly = true)
    public List<MovimientoInventarioResponse> listar() {

        return movimientoRepository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public MovimientoInventarioResponse buscarPorId(
            Integer id
    ) {

        MovimientoInventario movimiento =
                movimientoRepository.findById(id)
                        .orElseThrow(() ->
                                new RecursoNoEncontradoException("El movimiento no existe"));

        return mapper.toResponse(movimiento);
    }

    @Transactional(readOnly = true)
    public List<MovimientoInventarioResponse> listarPorMateriaPrima(
            Integer materiaPrimaId
    ) {

        return movimientoRepository.findByMateriaPrima(materiaPrimaId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MovimientoInventarioResponse> listarPorTipo(
            String tipo
    ) {

        return movimientoRepository.findByTipo(tipo)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }


    /**
     * Movimiento automatico de producto (produccion, venta, cancelacion): se registra como
     * REGISTRO_INFORMACION.
     */
    @Transactional(rollbackFor = Exception.class)
    public MovimientoProductoResponse crear(
            MovimientoProductoRequest request
    ) throws JsonProcessingException {

        return crearProducto(request, false);
    }

    /**
     * Ajuste manual de inventario de producto (endpoint de movimientos).
     * Se registra en la bitacora como AJUSTE_INVENTARIO con el saldo anterior y el posterior.
     */
    @Transactional(rollbackFor = Exception.class)
    public MovimientoProductoResponse registrarAjuste(
            MovimientoProductoRequest request
    ) throws JsonProcessingException {

        return crearProducto(request, true);
    }

    private MovimientoProductoResponse crearProducto(
            MovimientoProductoRequest request,
            boolean ajuste
    ) throws JsonProcessingException {

        validar(request.getInventarioId() != null || request.getProductoId() != null,
                request.getTipo(), request.getCantidad(), request.getCostoInicial());

        if (ajuste) {
            validarClaseManual(request);
        }

        InventarioProducto inventario = inventarioDeProducto(request);
        entityManager.flush();
        bloquearYActualizar(inventario);

        String nombre = inventario.getProducto().getNombre();
        BigDecimal saldoAnterior = inventario.getCantidad();

        inventario.setCantidad(nuevoSaldo(
                saldoAnterior, request.getTipo(), request.getCantidad(), nombre));
        inventario.setFechaActualizacion(LocalDateTime.now());

        MovimientoProducto movimiento = mapper.toEntity(request, inventario);

        BigDecimal costoVigente = costoVigenteProducto(inventario.getId());

        if (ENTRADA.equals(request.getTipo())) {
            movimiento.setCostoFinal(costoPromedio(
                    saldoAnterior, costoVigente, request.getCantidad(), request.getCostoInicial()));
        } else if (MERMA_PROCESO.equals(request.getClase())) {
            // HU-21: la merma de proceso saca el valor indicado; el resto lo absorbe lo que queda.
            BigDecimal valorUnitario = request.getCostoInicial() == null ? costoVigente : request.getCostoInicial();
            movimiento.setCostoInicial(valorUnitario);
            movimiento.setCostoFinal(costoTrasMerma(saldoAnterior, costoVigente, request.getCantidad(), valorUnitario));
        } else {
            movimiento.setCostoInicial(costoVigente);
            movimiento.setCostoFinal(costoVigente);
        }

        movimientoProductoRepository.save(movimiento);
        inventarioProductoRepository.save(inventario);

        if (ajuste) {
            logService.registrarCambio(TipoEvento.AJUSTE_INVENTARIO.name()
                    , (MERMA.equals(movimiento.getClase()) ? "merma" : "ajuste manual")
                            + " (" + movimiento.getTipo() + ") de " + nombre
                    , saldoAnterior
                    , inventario.getCantidad()
            );
        } else {
            logService.guardar(TipoEvento.REGISTRO_INFORMACION.name()
                    , "se ha hecho " + movimiento.getTipo() + " para " + nombre
                    , objectMapper.writeValueAsString(mapper.toResponse(movimiento))
            );
        }
        return mapper.toResponse(movimiento);
    }

    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> listarProductos() {

        return movimientoProductoRepository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }


    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> buscarPorIdProducto(
            Integer productoId
    ) {

        return movimientoProductoRepository.findByIdProducto(productoId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> listarPorTipoProducto(
            String tipo
    ) {

        return movimientoProductoRepository.findByTipo(tipo)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    /** Costo promedio vigente de la materia prima en un inventario (cero si aun no tiene movimientos). */
    @Transactional(readOnly = true)
    public BigDecimal costoVigenteMateria(Integer inventarioId) {

        return movimientoRepository
                .findLastMovimientoByInventarioId(inventarioId, PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .map(MovimientoInventario::getCostoFinal)
                .orElse(BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public BigDecimal costoVigenteProducto(Integer inventarioId) {

        return movimientoProductoRepository
                .findLastMovimientoByInventarioId(inventarioId, PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .map(MovimientoProducto::getCostoFinal)
                .orElse(BigDecimal.ZERO);
    }

    /** Costo promedio vigente de un producto: el del ultimo movimiento (cero si aun no tiene). */
    @Transactional(readOnly = true)
    public BigDecimal costoVigenteDelProducto(Integer productoId) {

        return movimientoProductoRepository
                .findLastMovimientoByProductoId(productoId, PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .map(MovimientoProducto::getCostoFinal)
                .orElse(BigDecimal.ZERO);
    }

    static BigDecimal costoPromedio(
            BigDecimal saldoAnterior,
            BigDecimal costoVigente,
            BigDecimal cantidad,
            BigDecimal costoEntrada
    ) {
        return saldoAnterior.multiply(costoVigente)
                .add(cantidad.multiply(costoEntrada))
                .divide(saldoAnterior.add(cantidad), 4, RoundingMode.HALF_UP);
    }

    /**
     * Costo que queda tras una salida que saca {@code valorUnitario} por unidad: el valor que tenia el inventario
     * menos el que sale, repartido en lo que queda. Si no queda nada, sigue el costo vigente.
     */
    static BigDecimal costoTrasMerma(
            BigDecimal saldoAnterior,
            BigDecimal costoVigente,
            BigDecimal cantidad,
            BigDecimal valorUnitario
    ) {
        BigDecimal queda = saldoAnterior.subtract(cantidad);
        if (queda.signum() <= 0) {
            return costoVigente;
        }
        BigDecimal valor = saldoAnterior.multiply(costoVigente).subtract(cantidad.multiply(valorUnitario));
        return valor.max(BigDecimal.ZERO).divide(queda, 4, RoundingMode.HALF_UP);
    }

    /**
     * El inventario del movimiento: el indicado por id o, si se indica el articulo, su inventario
     * (se abre en cero si todavia no existe).
     */
    private InventarioMateriaPrima inventarioDeMateria(MovimientoInventarioRequest request) {

        if (request.getInventarioId() != null) {
            return inventarioRepository.findById(request.getInventarioId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("El inventario no existe"));
        }
        MateriaPrima materia = materiaPrimaRepository.findById(request.getMateriaPrimaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));
        return inventarioSucursalService.materiaEn(materia);
    }

    private InventarioProducto inventarioDeProducto(MovimientoProductoRequest request) {

        if (request.getInventarioId() != null) {
            return inventarioProductoRepository.findById(request.getInventarioId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("El inventario no existe"));
        }
        Producto producto = productoRepository.findById(request.getProductoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));
        return inventarioSucursalService.productoEn(producto);
    }

    /** HU-14: merma o ajuste manual, siempre con motivo. */
    private void validarManual(MovimientoInventarioRequest request) {

        if (request.getMotivo() == null || request.getMotivo().isBlank()) {
            throw new SolicitudInvalidaException("El motivo es obligatorio en una merma o ajuste");
        }
        String clase = request.getClase() == null || request.getClase().isBlank()
                ? AJUSTE : request.getClase().trim().toUpperCase();
        if (!List.of(MERMA, AJUSTE, TOMA_FISICA).contains(clase)) {
            throw new SolicitudInvalidaException("La clase debe ser MERMA o AJUSTE");
        }
        if (MERMA.equals(clase) && !SALIDA.equals(request.getTipo())) {
            throw new SolicitudInvalidaException("Una merma siempre es una salida");
        }
        request.setClase(clase);
        request.setMotivo(request.getMotivo().trim());
    }

    /** HU-14: en un ajuste manual de producto la clase es MERMA o AJUSTE; las de produccion las pone el sistema. */
    private void validarClaseManual(MovimientoProductoRequest request) {

        String clase = request.getClase() == null || request.getClase().isBlank()
                ? AJUSTE : request.getClase().trim().toUpperCase();
        if (!List.of(MERMA, AJUSTE).contains(clase)) {
            throw new SolicitudInvalidaException("La clase debe ser MERMA o AJUSTE");
        }
        if (MERMA.equals(clase) && !SALIDA.equals(request.getTipo())) {
            throw new SolicitudInvalidaException("Una merma siempre es una salida");
        }
        request.setClase(clase);
    }

    private void validar(boolean hayInventario, String tipo, BigDecimal cantidad, BigDecimal costo) {

        if (!hayInventario) {
            throw new SolicitudInvalidaException("Debe indicar el inventario");
        }
        if (cantidad == null || cantidad.signum() <= 0) {
            throw new SolicitudInvalidaException("La cantidad debe ser mayor que cero");
        }
        if (!ENTRADA.equals(tipo) && !SALIDA.equals(tipo)) {
            throw new SolicitudInvalidaException("El tipo debe ser ENTRADA o SALIDA");
        }
        if (ENTRADA.equals(tipo) && (costo == null || costo.signum() < 0)) {
            throw new SolicitudInvalidaException(
                    "Una entrada debe indicar el costo unitario y no puede ser negativo");
        }
    }

    /**
     * Bloquea la fila del inventario (SELECT ... FOR UPDATE) y despues vuelve a leerla: quien llega segundo espera
     * a que el primero confirme y parte del saldo que ese dejo. Antes se hacia con refresh(PESSIMISTIC_WRITE),
     * que Hibernate ejecuta como "follow-on locking" (HHH000444): lee primero y bloquea despues, de modo que
     * dos movimientos simultaneos partian del mismo saldo y uno se perdia.
     */
    private void bloquearYActualizar(Object inventario) {

        entityManager.lock(inventario, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(inventario);
    }

    private BigDecimal nuevoSaldo(BigDecimal saldo, String tipo, BigDecimal cantidad, String nombre) {

        if (ENTRADA.equals(tipo)) {
            return saldo.add(cantidad);
        }
        if (saldo.compareTo(cantidad) < 0) {
            throw new SolicitudInvalidaException(
                    "No hay suficiente inventario de " + nombre
                            + ": disponible " + saldo.stripTrailingZeros().toPlainString()
                            + ", requerido " + cantidad.stripTrailingZeros().toPlainString());
        }
        return saldo.subtract(cantidad);
    }
}
