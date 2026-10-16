package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.ProducionEstado;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.config.TipoMoviento;
import ues.edu.sv.panaderia.excepcion.ConflictoException;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.entity.*;
import ues.edu.sv.panaderia.modelo.mapper.ProduccionMapper;
import ues.edu.sv.panaderia.repository.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProduccionService {

    private static final Map<ProducionEstado, Set<ProducionEstado>> TRANSICIONES = Map.of(
            ProducionEstado.PENDIENTE, EnumSet.of(ProducionEstado.CREADO, ProducionEstado.PRODUCION,
                    ProducionEstado.TERMINADO, ProducionEstado.CANCELADO),
            ProducionEstado.CREADO, EnumSet.of(ProducionEstado.PRODUCION,
                    ProducionEstado.TERMINADO, ProducionEstado.CANCELADO),
            ProducionEstado.PRODUCION, EnumSet.of(ProducionEstado.TERMINADO, ProducionEstado.CANCELADO),
            ProducionEstado.TERMINADO, EnumSet.noneOf(ProducionEstado.class),
            ProducionEstado.CANCELADO, EnumSet.noneOf(ProducionEstado.class)
    );

    private final ProduccionRepository produccionRepository;
    private final ProductoRepository productoRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final FormulaRepository formulaRepository;
    private final MovimientoInventarioService movimientoInventarioService;
    private final ProduccionMapper produccionMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ProduccionResponse crear(ProduccionRequest request) throws JsonProcessingException {

        if (request.getCantidad() == null ||
                request.getCantidad() <= 0) {
            throw new SolicitudInvalidaException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        Producto producto = productoRepository.findById(
                request.getProductoId()
        ).orElseThrow(() ->
                new RecursoNoEncontradoException(
                        "El producto no existe"
                ));

        Formula formula = formulaRepository.findById(
                request.getFormulaId()
        ).orElseThrow(() ->
                new RecursoNoEncontradoException(
                        "La formula no existe"
                ));

        if (!formula.getProducto().getId().equals(producto.getId())) {
            throw new SolicitudInvalidaException(
                    "La formula '" + formula.getNombre() + "' no corresponde al producto '"
                            + producto.getNombre() + "'");
        }

        Produccion produccion =
                produccionMapper.toEntity(
                        request,
                        producto,
                        formula
                );
        produccion.setEstado(ProducionEstado.PENDIENTE.name());

        produccion =
                produccionRepository.save(produccion);

        logService.guardar(
                TipoEvento.REGISTRO_INFORMACION.name(),
                "se ha registrado una producion para "+producto.getNombre() + " con la formula "+formula.getNombre(),
                objectMapper.writeValueAsString(produccionMapper.toResponse(produccion))
                );
        return produccionMapper.toResponse(produccion);
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listar() {

        return produccionRepository.findAll()
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProduccionResponse buscarPorId(Integer id) {

        return produccionMapper.toResponse(buscar(id));
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listarPorProducto(
            Integer productoId
    ) {

        return produccionRepository
                .findByProductoId(productoId)
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listarPorEstado(
            String estado
    ) {

        return produccionRepository
                .findByEstado(estado)
                .stream()
                .map(produccionMapper::toResponse)
                .toList();
    }

    @Transactional
    public ProduccionResponse cambiarEstado(
            Integer id,
            String estado
    ) throws JsonProcessingException {

        Produccion produccion = buscar(id);

        ProducionEstado actual = estadoDe(produccion.getEstado());
        ProducionEstado destino = estadoDe(estado);

        if (!TRANSICIONES.get(actual).contains(destino)) {
            throw new ConflictoException(
                    "No se puede pasar una produccion de " + actual + " a " + destino);
        }

        if (destino == ProducionEstado.TERMINADO) {
            registrarInventario(produccion);
        }

        produccion.setEstado(destino.name());
        produccion = produccionRepository.save(produccion);

        logService.guardar(
                TipoEvento.ACTUALIZACION_INFORMACION.name(),
                "se ha cambiado el estado de la producion de " + actual + " a " + destino,
                objectMapper.writeValueAsString(produccionMapper.toResponse(produccion))
        );
        return produccionMapper.toResponse(produccion);
    }

    @Transactional
    public void eliminar(Integer id) {

        Produccion produccion = buscar(id);

        if (ProducionEstado.TERMINADO.name().equals(produccion.getEstado())) {
            throw new ConflictoException(
                    "No se puede eliminar una produccion terminada: ya movio el inventario");
        }

        produccionRepository.delete(produccion);
    }

    private void registrarInventario(Produccion produccion) throws JsonProcessingException {

        Formula formula = produccion.getFormula();
        BigDecimal lotes = BigDecimal.valueOf(produccion.getCantidad());

        InventarioProducto inventarioProducto = produccion.getProducto().getInventario();
        if (inventarioProducto == null) {
            throw new SolicitudInvalidaException(
                    "El producto '" + produccion.getProducto().getNombre() + "' no tiene inventario");
        }

        verificarFactibilidad(formula, lotes);

        BigDecimal costoUnitario = calculoDeCosto(formula);

        for (FormulaDetalle detalle : formula.getDetalles()) {
            MovimientoInventarioRequest salida = new MovimientoInventarioRequest();
            salida.setInventarioId(detalle.getMateriaPrima().getInventario().getId());
            salida.setTipo(TipoMoviento.SALIDA.name());
            salida.setCantidad(detalle.getCantidad().multiply(lotes));
            salida.setMotivo("Produccion #" + produccion.getId() + " de " + produccion.getProducto().getNombre());
            movimientoInventarioService.crear(salida);

            produccion.getDetalles().add(ProduccionDetalle.builder()
                    .produccion(produccion)
                    .materiaPrima(detalle.getMateriaPrima())
                    .cantidad(salida.getCantidad())
                    .build());
        }

        MovimientoProductoRequest entrada = new MovimientoProductoRequest();
        entrada.setInventarioId(inventarioProducto.getId());
        entrada.setTipo(TipoMoviento.ENTRADA.name());
        entrada.setCantidad(lotes.multiply(formula.getCantidadProduccion()));
        entrada.setMotivo("Produccion #" + produccion.getId());
        entrada.setCostoInicial(costoUnitario);
        movimientoInventarioService.crear(entrada);
    }

    private void verificarFactibilidad(Formula formula, BigDecimal lotes) {

        if (formula.getDetalles().isEmpty()) {
            throw new SolicitudInvalidaException(
                    "La formula '" + formula.getNombre() + "' no tiene insumos");
        }

        List<String> faltantes = new ArrayList<>();

        for (FormulaDetalle detalle : formula.getDetalles()) {
            MateriaPrima materia = detalle.getMateriaPrima();
            BigDecimal requerido = detalle.getCantidad().multiply(lotes);
            BigDecimal disponible = materia.getInventario() == null
                    ? BigDecimal.ZERO
                    : materia.getInventario().getCantidad();

            if (materia.getInventario() == null) {
                faltantes.add(materia.getNombre() + " (sin inventario)");
            } else if (disponible.compareTo(requerido) < 0) {
                faltantes.add(materia.getNombre() + " (faltan "
                        + requerido.subtract(disponible).stripTrailingZeros().toPlainString()
                        + " " + materia.getUnidadMedida() + ")");
            }
        }

        if (!faltantes.isEmpty()) {
            throw new SolicitudInvalidaException(
                    "Insumos insuficientes: " + String.join(", ", faltantes));
        }
    }

    protected BigDecimal calculoDeCosto(Formula formula) {

        BigDecimal costo = BigDecimal.ZERO;

        for (FormulaDetalle d : formula.getDetalles()) {

            InventarioMateriaPrima inventario = d.getMateriaPrima().getInventario();

            BigDecimal costoVigente = inventario == null
                    ? BigDecimal.ZERO
                    : movimientoInventarioRepository
                            .findLastMovimientoByInventarioId(inventario.getId(), PageRequest.of(0, 1))
                            .stream()
                            .findFirst()
                            .map(MovimientoInventario::getCostoFinal)
                            .orElse(BigDecimal.ZERO);

            costo = costo.add(d.getCantidad().multiply(costoVigente));
        }

        return costo.divide(formula.getCantidadProduccion(), 4, RoundingMode.HALF_UP);
    }

    private Produccion buscar(Integer id) {

        return produccionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La producción no existe"));
    }

    private ProducionEstado estadoDe(String estado) {

        try {
            return ProducionEstado.valueOf(estado == null ? "" : estado.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new SolicitudInvalidaException(
                    "Estado no valido: " + estado + ". Use uno de " + List.of(ProducionEstado.values()));
        }
    }
}
