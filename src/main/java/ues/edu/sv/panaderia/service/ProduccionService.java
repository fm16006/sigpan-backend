package ues.edu.sv.panaderia.service;

import java.math.RoundingMode;
import ues.edu.sv.panaderia.excepcion.InsumosInsuficientesException;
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
    private final FormulaVersionService versionService;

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

        // HU-22: se compara contra la existencia al planificar.
        List<InsumosInsuficientesException.Faltante> faltantes =
                faltantes(explosionMaterialesService.calcular(formula, BigDecimal.valueOf(request.getCantidad())));
        if (!faltantes.isEmpty() && !Boolean.TRUE.equals(request.getConfirmarConFaltante())) {
            throw new InsumosInsuficientesException("Insumos insuficientes: " + describir(faltantes), faltantes);
        }

        Produccion produccion =
                produccionMapper.toEntity(
                        request,
                        producto,
                        formula,
                        inventarioSucursalService.principal()
                );
        produccion.setEstado(ProducionEstado.PENDIENTE.name());
        produccion.setFormulaVersion(versionService.registrar(formula));
        if (!faltantes.isEmpty()) {
            String constancia = describir(faltantes);
            produccion.setFaltantes(constancia.length() > 500 ? constancia.substring(0, 499) + "…" : constancia);
        }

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

    /** HU-22: lo que faltaria para producir esa cantidad de lotes, sin guardar nada. */
    @Transactional(readOnly = true)
    public List<InsumosInsuficientesException.Faltante> factibilidad(Integer formulaId, Integer cantidad) {

        if (cantidad == null || cantidad <= 0) {
            throw new SolicitudInvalidaException("La cantidad debe ser mayor que cero");
        }
        Formula formula = formulaRepository.findById(formulaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La formula no existe"));
        return faltantes(explosionMaterialesService.calcular(formula, BigDecimal.valueOf(cantidad)));
    }

    @Transactional
    public ProduccionResponse cambiarEstado(
            Integer id,
            String estado
    ) throws JsonProcessingException {
        return cambiarEstado(id, estado, null);
    }

    /** HU-21: al terminar se puede indicar lo que realmente salio. */
    @Transactional
    public ProduccionResponse cambiarEstado(
            Integer id,
            String estado,
            BigDecimal cantidadObtenida
    ) throws JsonProcessingException {

        Produccion produccion = buscar(id);

        ProducionEstado actual = estadoDe(produccion.getEstado());
        ProducionEstado destino = estadoDe(estado);

        if (!TRANSICIONES.get(actual).contains(destino)) {
            throw new ConflictoException(
                    "No se puede pasar una produccion de " + actual + " a " + destino);
        }

        if (destino == ProducionEstado.TERMINADO) {
            registrarInventario(produccion, cantidadObtenida);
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

    private void registrarInventario(Produccion produccion, BigDecimal obtenida) throws JsonProcessingException {

        Formula formula = produccion.getFormula();
        BigDecimal lotes = BigDecimal.valueOf(produccion.getCantidad());

        InventarioProducto inventarioProducto =
                inventarioSucursalService.productoEn(produccion.getProducto());

        List<ExplosionMaterialesService.InsumoRequerido> requeridos =
                explosionMaterialesService.calcular(formula, lotes);

        verificarFactibilidad(formula, requeridos);

        BigDecimal costoUnitario = costoFormulaService.calcular(formula).getCostoUnitario();

        for (ExplosionMaterialesService.InsumoRequerido requerido : requeridos) {
            MovimientoInventarioRequest salida = new MovimientoInventarioRequest();
            salida.setInventarioId(inventarioSucursalService.materiaEn(requerido.materiaPrima()).getId());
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

        BigDecimal planificada = lotes.multiply(formula.getCantidadProduccion());
        BigDecimal real = obtenida == null ? planificada : obtenida;
        if (real.signum() < 0) {
            throw new SolicitudInvalidaException("La cantidad obtenida no puede ser negativa");
        }
        BigDecimal merma = planificada.subtract(real);
        produccion.setCantidadObtenida(real);
        produccion.setMermaProceso(merma);

        if (real.signum() > 0) {
            // El costo de lo que se perdio lo absorbe lo que si salio.
            BigDecimal costoReal = costoUnitario.multiply(planificada).divide(real, 4, RoundingMode.HALF_UP);
            MovimientoProductoRequest entrada = new MovimientoProductoRequest();
            entrada.setInventarioId(inventarioProducto.getId());
            entrada.setTipo(TipoMoviento.ENTRADA.name());
            entrada.setCantidad(real);
            entrada.setMotivo("Produccion #" + produccion.getId());
            entrada.setCostoInicial(costoReal);
            movimientoInventarioService.crear(entrada);
        }
        if (merma.signum() != 0) {
            logService.registrarCambio(TipoEvento.AJUSTE_INVENTARIO.name(),
                    "merma de proceso en la produccion " + produccion.getId() + " de "
                            + produccion.getProducto().getNombre(),
                    Map.of("planificada", planificada), Map.of("obtenida", real, "merma", merma));
        }
    }

    private void verificarFactibilidad(
            Formula formula,
            List<ExplosionMaterialesService.InsumoRequerido> requeridos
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
                    inventarioSucursalService.existenciaMateria(materia.getId());

            if (disponible.compareTo(requerido) < 0) {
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

    private List<InsumosInsuficientesException.Faltante> faltantes(
            List<ExplosionMaterialesService.InsumoRequerido> requeridos) {

        List<InsumosInsuficientesException.Faltante> faltantes = new ArrayList<>();
        for (ExplosionMaterialesService.InsumoRequerido insumo : requeridos) {
            MateriaPrima materia = insumo.materiaPrima();
            BigDecimal disponible = inventarioSucursalService.existenciaMateria(materia.getId());
            if (disponible.compareTo(insumo.cantidadRequerida()) < 0) {
                faltantes.add(new InsumosInsuficientesException.Faltante(materia.getId(), materia.getNombre(),
                        materia.getUnidadMedida(), insumo.cantidadRequerida(), disponible,
                        insumo.cantidadRequerida().subtract(disponible)));
            }
        }
        return faltantes;
    }

    private static String describir(List<InsumosInsuficientesException.Faltante> faltantes) {
        return faltantes.stream()
                .map(f -> f.materiaPrima() + " (faltan " + f.falta().stripTrailingZeros().toPlainString()
                        + " " + f.unidad() + ")")
                .collect(java.util.stream.Collectors.joining(", "));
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
