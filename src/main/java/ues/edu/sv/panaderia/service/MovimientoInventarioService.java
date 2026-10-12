package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.entity.InventarioMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MovimientoInventario;
import ues.edu.sv.panaderia.modelo.mapper.MovimientoInventarioMapper;
import ues.edu.sv.panaderia.repository.InventarioMateriaPrimaRepository;
import ues.edu.sv.panaderia.repository.MovimientoInventarioRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MovimientoInventarioService {

    private final MovimientoInventarioRepository movimientoRepository;
    private final InventarioMateriaPrimaRepository inventarioRepository;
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

        movimientoRepository.save(
                mapper.toEntity(
                        request,
                        inventario
                )
        );

        inventarioRepository.save(inventario);

        MovimientoInventario movimiento =
                movimientoRepository
                        .findAll()
                        .get(movimientoRepository.findAll().size() - 1);

        logService.guardar(TipoEvento.REGISTRO_INFORMACION.name()
                , "se ha hecho "+movimiento.getTipo()+"para "+inventario.getMateriaPrima().getNombre()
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
    public List<MovimientoInventarioResponse> listarPorInventario(
            Integer inventarioId
    ) {

        return movimientoRepository
                .findByInventarioIdOrderByFechaDesc(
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
}