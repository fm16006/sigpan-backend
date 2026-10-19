package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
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
    private final FormulaRepository formulaRepository;
    private final MovimientoInventarioService movimientoInventarioService;
    private final ProduccionMapper produccionMapper;
    private final LogService logService;
    private final ObjectMapper objectMapper;
    private final CostoFormulaService costoFormulaService;
    private final ExplosionMaterialesService explosionMaterialesService;
    private final InventarioSucursalService inventarioSucursalService;

    @Transactional
    public ProduccionResponse crear(ProduccionRequest request) throws JsonProcessingException {

        return crear(request, null);
    }

    /**
     * Registra la orden en la sucursal pedida; si no se indica, en la del usuario que la registra
     * (o en la principal).
     */
    @Transactional
    public ProduccionResponse crear(ProduccionRequest request, Integer usuarioId) throws JsonProcessingException {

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

        ReglasProducto.exigirElaborado(producto);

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

        Sucursal sucursal = inventarioSucursalService.sucursalDe(request.getSucursalId(), usuarioId);
        if (!Boolean.TRUE.equals(sucursal.getActivo())) {
            throw new SolicitudInvalidaException("La sucursal " + sucursal.getNombre() + " está desactivada");
        }

        Produccion produccion =
                produccionMapper.toEntity(
                        request,
                        producto,
                        formula,
                        sucursal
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

        Sucursal sucursal = produccion.getSucursal();
        InventarioProducto inventarioProducto =
                inventarioSucursalService.productoEn(produccion.getProducto(), sucursal);

        List<ExplosionMaterialesService.InsumoRequerido> requeridos =
                explosionMaterialesService.calcular(formula, lotes);

        verificarFactibilidad(formula, requeridos, sucursal);

        BigDecimal costoUnitario = costoFormulaService.calcular(formula, sucursal.getId()).getCostoUnitario();

        for (ExplosionMaterialesService.InsumoRequerido requerido : requeridos) {
            MovimientoInventarioRequest salida = new MovimientoInventarioRequest();
            salida.setInventarioId(inventarioSucursalService.materiaEn(requerido.materiaPrima(), sucursal).getId());
            salida.setTipo(TipoMoviento.SALIDA.name());
            salida.setCantidad(requerido.cantidadRequerida());
            salida.setMotivo("Produccion #" + produccion.getId() + " de " + produccion.getProducto().getNombre());
            movimientoInventarioService.crear(salida);

            produccion.getDetalles().add(ProduccionDetalle.builder()
                    .produccion(produccion)
                    .materiaPrima(requerido.materiaPrima())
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

    private void verificarFactibilidad(
            Formula formula,
            List<ExplosionMaterialesService.InsumoRequerido> requeridos,
            Sucursal sucursal
    ) {

        if (formula.getDetalles().isEmpty()) {
            throw new SolicitudInvalidaException(
                    "La formula '" + formula.getNombre() + "' no tiene insumos");
        }

        List<String> faltantes = new ArrayList<>();

        for (ExplosionMaterialesService.InsumoRequerido insumo : requeridos) {
            MateriaPrima materia = insumo.materiaPrima();
            BigDecimal requerido = insumo.cantidadRequerida();
            BigDecimal disponible =
                    inventarioSucursalService.existenciaMateria(materia.getId(), sucursal.getId());

            if (disponible.compareTo(requerido) < 0) {
                faltantes.add(materia.getNombre() + " (faltan "
                        + requerido.subtract(disponible).stripTrailingZeros().toPlainString()
                        + " " + materia.getUnidadMedida() + ")");
            }
        }

        if (!faltantes.isEmpty()) {
            throw new SolicitudInvalidaException(
                    "Insumos insuficientes en " + sucursal.getNombre() + ": " + String.join(", ", faltantes));
        }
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
