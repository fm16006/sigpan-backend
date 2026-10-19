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
import java.util.Optional;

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

    /**
     * Movimiento automatico (produccion, venta, cancelacion): se registra como
     * REGISTRO_INFORMACION.
     */
    @Transactional
    public MovimientoInventarioResponse crear(
            MovimientoInventarioRequest request
    ) throws JsonProcessingException {

        return crearInsumo(request, false);
    }

    /**
     * Ajuste manual de inventario de materia prima (endpoint de movimientos).
     * Se registra en la bitacora como AJUSTE_INVENTARIO con el saldo anterior y el posterior.
     */
    @Transactional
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

        if (ENTRADA.equals(request.getTipo())
                && (request.getDocumento() == null || request.getDocumento().isBlank())) {
            throw new SolicitudInvalidaException("El número de documento es obligatorio para una entrada");
        }

        InventarioMateriaPrima inventario = inventarioDeMateria(request);
        entityManager.flush();
        entityManager.refresh(inventario, LockModeType.PESSIMISTIC_WRITE);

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

        movimientoRepository.save(movimiento);
        inventarioRepository.save(inventario);

        if (ajuste) {
            logService.registrarCambio(TipoEvento.AJUSTE_INVENTARIO.name()
                    , "ajuste manual (" + movimiento.getTipo() + ") de " + nombre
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

        return listar(null);
    }

    /** Movimientos de materia prima de una sucursal; con {@code sucursalId} null, los de todas. */
    @Transactional(readOnly = true)
    public List<MovimientoInventarioResponse> listar(Integer sucursalId) {

        return (sucursalId == null
                ? movimientoRepository.findAll()
                : movimientoRepository.findBySucursalId(inventarioSucursalService.validarSucursal(sucursalId)))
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

        return listarPorMateriaPrima(materiaPrimaId, null);
    }

    /** Kardex de una materia prima en una sucursal; con {@code sucursalId} null, el de todas. */
    @Transactional(readOnly = true)
    public List<MovimientoInventarioResponse> listarPorMateriaPrima(
            Integer materiaPrimaId,
            Integer sucursalId
    ) {

        return (sucursalId == null
                ? movimientoRepository.findByMateriaPrima(materiaPrimaId)
                : movimientoRepository.findByMateriaPrimaAndSucursal(
                        materiaPrimaId, inventarioSucursalService.validarSucursal(sucursalId)))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MovimientoInventarioResponse> listarPorTipo(
            String tipo
    ) {

        return listarPorTipo(tipo, null);
    }

    @Transactional(readOnly = true)
    public List<MovimientoInventarioResponse> listarPorTipo(
            String tipo,
            Integer sucursalId
    ) {

        return (sucursalId == null
                ? movimientoRepository.findByTipo(tipo)
                : movimientoRepository.findByTipoAndSucursalId(
                        tipo, inventarioSucursalService.validarSucursal(sucursalId)))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }


    /**
     * Movimiento automatico de producto (produccion, venta, cancelacion): se registra como
     * REGISTRO_INFORMACION.
     */
    @Transactional
    public MovimientoProductoResponse crear(
            MovimientoProductoRequest request
    ) throws JsonProcessingException {

        return crearProducto(request, false);
    }

    /**
     * Ajuste manual de inventario de producto (endpoint de movimientos).
     * Se registra en la bitacora como AJUSTE_INVENTARIO con el saldo anterior y el posterior.
     */
    @Transactional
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

        InventarioProducto inventario = inventarioDeProducto(request);
        entityManager.flush();
        entityManager.refresh(inventario, LockModeType.PESSIMISTIC_WRITE);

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
        } else {
            movimiento.setCostoInicial(costoVigente);
            movimiento.setCostoFinal(costoVigente);
        }

        movimientoProductoRepository.save(movimiento);
        inventarioProductoRepository.save(inventario);

        if (ajuste) {
            logService.registrarCambio(TipoEvento.AJUSTE_INVENTARIO.name()
                    , "ajuste manual (" + movimiento.getTipo() + ") de " + nombre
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

        return listarProductos(null);
    }

    /** Movimientos de producto de una sucursal; con {@code sucursalId} null, los de todas. */
    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> listarProductos(Integer sucursalId) {

        return (sucursalId == null
                ? movimientoProductoRepository.findAll()
                : movimientoProductoRepository.findBySucursalId(inventarioSucursalService.validarSucursal(sucursalId)))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }


    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> buscarPorIdProducto(
            Integer productoId
    ) {

        return buscarPorIdProducto(productoId, null);
    }

    /** Kardex de un producto en una sucursal; con {@code sucursalId} null, el de todas. */
    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> buscarPorIdProducto(
            Integer productoId,
            Integer sucursalId
    ) {

        return (sucursalId == null
                ? movimientoProductoRepository.findByIdProducto(productoId)
                : movimientoProductoRepository.findByProductoAndSucursal(
                        productoId, inventarioSucursalService.validarSucursal(sucursalId)))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> listarPorTipoProducto(
            String tipo
    ) {

        return listarPorTipoProducto(tipo, null);
    }

    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> listarPorTipoProducto(
            String tipo,
            Integer sucursalId
    ) {

        return (sucursalId == null
                ? movimientoProductoRepository.findByTipo(tipo)
                : movimientoProductoRepository.findByTipoAndSucursalId(
                        tipo, inventarioSucursalService.validarSucursal(sucursalId)))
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

    /**
     * Costo promedio vigente de un producto en una sucursal; si esa sucursal aun no tiene movimientos
     * (o {@code sucursalId} es null) se usa el ultimo costo registrado en cualquier sucursal.
     */
    @Transactional(readOnly = true)
    public BigDecimal costoVigenteProductoEn(Integer productoId, Integer sucursalId) {

        if (sucursalId != null) {
            Optional<InventarioProducto> inventario =
                    inventarioProductoRepository.findByProductoIdAndSucursalId(productoId, sucursalId);
            if (inventario.isPresent() && inventario.get().getId() != null) {
                Optional<MovimientoProducto> ultimo = movimientoProductoRepository
                        .findLastMovimientoByInventarioId(inventario.get().getId(), PageRequest.of(0, 1))
                        .stream().findFirst();
                if (ultimo.isPresent()) {
                    return ultimo.get().getCostoFinal();
                }
            }
        }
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
     * El inventario del movimiento: el indicado por id o, si se indica la materia prima, el de la sucursal
     * pedida (por defecto la principal), que se abre en cero si todavia no existe.
     */
    private InventarioMateriaPrima inventarioDeMateria(MovimientoInventarioRequest request) {

        if (request.getInventarioId() != null) {
            return inventarioRepository.findById(request.getInventarioId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("El inventario no existe"));
        }
        MateriaPrima materia = materiaPrimaRepository.findById(request.getMateriaPrimaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("La materia prima no existe"));
        return inventarioSucursalService.materiaEn(materia,
                inventarioSucursalService.sucursalDe(request.getSucursalId(), null));
    }

    private InventarioProducto inventarioDeProducto(MovimientoProductoRequest request) {

        if (request.getInventarioId() != null) {
            return inventarioProductoRepository.findById(request.getInventarioId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("El inventario no existe"));
        }
        Producto producto = productoRepository.findById(request.getProductoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe"));
        return inventarioSucursalService.productoEn(producto,
                inventarioSucursalService.sucursalDe(request.getSucursalId(), null));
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
