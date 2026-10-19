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
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.entity.MovimientoProducto;
import ues.edu.sv.panaderia.modelo.mapper.MovimientoInventarioMapper;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.InventarioProductoRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;
import ues.edu.sv.panaderia.repository.MovimientoProductoRepository;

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

        validar(request.getInventarioId(), request.getTipo(),
                request.getCantidad(), request.getCostoInicial());

        if (ENTRADA.equals(request.getTipo())
                && (request.getDocumento() == null || request.getDocumento().isBlank())) {
            throw new SolicitudInvalidaException("El número de documento es obligatorio para una entrada");
        }

        InventarioMateriaPrima inventario =
                inventarioRepository.findById(
                        request.getInventarioId()
                ).orElseThrow(() ->
                        new RecursoNoEncontradoException(
                                "El inventario no existe"
                        ));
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
            Integer inventarioId
    ) {

        return movimientoRepository
                .findByMateriaPrima(
                        inventarioId
                )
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

        validar(request.getInventarioId(), request.getTipo(),
                request.getCantidad(), request.getCostoInicial());

        InventarioProducto inventario =
                inventarioProductoRepository.findById(
                        request.getInventarioId()
                ).orElseThrow(() ->
                        new RecursoNoEncontradoException(
                                "El inventario no existe"
                        ));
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

        return movimientoProductoRepository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }


    @Transactional(readOnly = true)
    public List<MovimientoProductoResponse> buscarPorIdProducto(
            Integer inventarioId
    ) {

        return movimientoProductoRepository
                .findByIdProducto(
                        inventarioId
                )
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

    @Transactional(readOnly = true)
    public BigDecimal costoVigenteProducto(Integer inventarioId) {

        return movimientoProductoRepository
                .findLastMovimientoByInventarioId(inventarioId, PageRequest.of(0, 1))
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

    private void validar(Integer inventarioId, String tipo, BigDecimal cantidad, BigDecimal costo) {

        if (inventarioId == null) {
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
