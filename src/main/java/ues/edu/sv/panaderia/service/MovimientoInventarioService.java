package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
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

    private final MovimientoInventarioRepository movimientoRepository;
    private final InventarioMateriaPrimaRepository inventarioRepository;
    private final MovimientoProductoRepository movimientoProductoRepository;
    private final InventarioProductoRepository inventarioProductoRepository;
    private final MovimientoInventarioMapper mapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public MovimientoInventarioResponse crear(
            MovimientoInventarioRequest request
    ) throws JsonProcessingException {

        if (request.getInventarioId() == null) {
            throw new RuntimeException(
                    "Debe indicar el inventario"
            );
        }

        if (request.getCantidad() == null ||
                request.getCantidad()
                        .compareTo(BigDecimal.ZERO) <= 0) {

            throw new RuntimeException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        if (request.getTipo() == null ||
                (!request.getTipo().equals("ENTRADA") &&
                        !request.getTipo().equals("SALIDA"))) {

            throw new RuntimeException(
                    "El tipo debe ser ENTRADA o SALIDA"
            );
        }

        InventarioMateriaPrima inventario =
                inventarioRepository.findById(
                        request.getInventarioId()
                ).orElseThrow(() ->
                        new RuntimeException(
                                "El inventario no existe"
                        ));

        BigDecimal cantidadActual =
                inventario.getCantidad();

        BigDecimal cantidadMovimiento =
                request.getCantidad();

        if (request.getTipo().equals("ENTRADA")) {

            inventario.setCantidad(
                    cantidadActual.add(cantidadMovimiento)
            );

        } else {

            if (cantidadActual.compareTo(
                    cantidadMovimiento) < 0) {

                throw new RuntimeException(
                        "No hay suficiente inventario disponible"
                );
            }

            inventario.setCantidad(
                    cantidadActual.subtract(
                            cantidadMovimiento
                    )
            );
        }

        inventario.setFechaActualizacion(
                LocalDateTime.now()
        );

        MovimientoInventario movimiento = mapper.toEntity(
                request,
                inventario
        );
        //calcular el costo

        MovimientoInventario ultimo = movimientoRepository
                .findLastMovimientoByInventarioId(
                        inventario.getId(),
                        PageRequest.of(0, 1)
                )
                .stream()
                .findFirst()
                .orElse(null);

        if (ultimo != null && request.getTipo().equals("ENTRADA")) {
            //unidades y costo final del ultimo
            BigDecimal cantidadAnterior = ultimo.getCantidad();
            BigDecimal costoFinalAnterior = ultimo.getCostoFinal();

            BigDecimal constoFinalActual = BigDecimal.ZERO;
            if (!inventario.getCantidad().equals(BigDecimal.ZERO)) {
                constoFinalActual = costoFinalAnterior.multiply(cantidadAnterior)
                        .add(movimiento.getCostoInicial().multiply(movimiento.getCantidad()))
                        .divide(cantidadAnterior.add(movimiento.getCantidad()), 4,
                                RoundingMode.HALF_UP);
            }

            movimiento.setCostoFinal(constoFinalActual);
        } else if (ultimo != null && request.getTipo().equals("SALIDA")) {
            movimiento.setCostoInicial(ultimo.getCostoFinal());
            movimiento.setCostoFinal(ultimo.getCostoFinal());
        }else{
            movimiento.setCostoFinal(movimiento.getCostoInicial());
        }


        movimientoRepository.save(
                movimiento
        );
        inventarioRepository.save(inventario);

        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name()
                , "se ha hecho " + movimiento.getTipo() + "para " + inventario.getMateriaPrima().getNombre()
                , objectMapper.writeValueAsString(mapper.toResponse(movimiento))
        );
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
                                new RuntimeException(
                                        "El movimiento no existe"
                                ));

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


    @Transactional
    public MovimientoProductoResponse crear(
            MovimientoProductoRequest request
    ) throws JsonProcessingException {

        if (request.getInventarioId() == null) {
            throw new RuntimeException(
                    "Debe indicar el inventario"
            );
        }

        if (request.getCantidad() == null ||
                request.getCantidad()
                        .compareTo(BigDecimal.ZERO) <= 0) {

            throw new RuntimeException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        if (request.getTipo() == null ||
                (!request.getTipo().equals("ENTRADA") &&
                        !request.getTipo().equals("SALIDA"))) {

            throw new RuntimeException(
                    "El tipo debe ser ENTRADA o SALIDA"
            );
        }

        InventarioProducto inventario =
                inventarioProductoRepository.findById(
                        request.getInventarioId()
                ).orElseThrow(() ->
                        new RuntimeException(
                                "El inventario no existe"
                        ));

        BigDecimal cantidadActual =
                inventario.getCantidad();

        BigDecimal cantidadMovimiento =
                request.getCantidad();

        if (request.getTipo().equals("ENTRADA")) {

            inventario.setCantidad(
                    cantidadActual.add(cantidadMovimiento)
            );

        } else {

            if (cantidadActual.compareTo(
                    cantidadMovimiento) < 0) {

                throw new RuntimeException(
                        "No hay suficiente inventario disponible"
                );
            }

            inventario.setCantidad(
                    cantidadActual.subtract(
                            cantidadMovimiento
                    )
            );
        }

        inventario.setFechaActualizacion(
                LocalDateTime.now()
        );

        MovimientoProducto movimiento = mapper.toEntity(
                request,
                inventario
        );

        //calcular el costo
        MovimientoInventario ultimo = movimientoProductoRepository
                .findLastMovimientoByInventarioId(
                        inventario.getId(),
                        PageRequest.of(0, 1)
                )
                .stream()
                .findFirst()
                .orElse(null);

        if (ultimo != null && request.getTipo().equals("ENTRADA")) {
            //unidades y costo final del ultimo
            BigDecimal cantidadAnterior = ultimo.getCantidad();
            BigDecimal costoFinalAnterior = ultimo.getCostoFinal();

            BigDecimal constoFinalActual = BigDecimal.ZERO;
            if (!inventario.getCantidad().equals(BigDecimal.ZERO)) {
                constoFinalActual = costoFinalAnterior.multiply(cantidadAnterior)
                        .add(movimiento.getCostoInicial().multiply(movimiento.getCantidad()))
                        .divide(cantidadAnterior.add(movimiento.getCantidad()), 4,
                                RoundingMode.HALF_UP);
            }

            movimiento.setCostoFinal(constoFinalActual);
        } else if (ultimo != null && request.getTipo().equals("SALIDA")) {
            movimiento.setCostoInicial(ultimo.getCostoFinal());
            movimiento.setCostoFinal(ultimo.getCostoFinal());
        }else{
            movimiento.setCostoFinal(movimiento.getCostoInicial());
        }

        movimientoProductoRepository.save(
                movimiento
        );

        inventarioProductoRepository.save(inventario);

        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name()
                , "se ha hecho " + movimiento.getTipo() + "para " + inventario.getProducto().getNombre()
                , objectMapper.writeValueAsString(mapper.toResponse(movimiento))
        );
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
}