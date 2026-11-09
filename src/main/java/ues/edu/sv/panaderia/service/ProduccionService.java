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
import ues.edu.sv.panaderia.modelo.dto.response.CostoUnitarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ExplosionMaterialesResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.modelo.entity.*;
import ues.edu.sv.panaderia.modelo.mapper.ProduccionMapper;
import ues.edu.sv.panaderia.repository.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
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

    /** HU-21: lo obtenido de una orden no puede pasar de este multiplo de lo planificado (sobreproduccion creible). */
    static final BigDecimal MAXIMO_OBTENIDO_SOBRE_PLANIFICADO = new BigDecimal("2");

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
                objectMapper.writeValueAsString(respuesta(produccion))
                );
        return respuesta(produccion);
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listar() {

        return respuestas(produccionRepository.findAll());
    }

    @Transactional(readOnly = true)
    public ProduccionResponse buscarPorId(Integer id) {

        return respuesta(buscar(id));
    }

    /** DEF-23: vista previa de los insumos de la orden con la version de la formula con que se confirmo. */
    @Transactional(readOnly = true)
    public ExplosionMaterialesResponse explosion(Integer id) {

        Produccion produccion = buscar(id);
        return explosionMaterialesService.explosionarOrden(
                versionService.formulaConfirmada(produccion), BigDecimal.valueOf(produccion.getCantidad()));
    }

    /** DEF-23: costo de la orden con su version de la formula y el costo vigente de cada insumo. */
    @Transactional(readOnly = true)
    public CostoUnitarioResponse costo(Integer id) {

        return costoFormulaService.calcular(versionService.formulaConfirmada(buscar(id)));
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listarPorProducto(
            Integer productoId
    ) {

        return respuestas(produccionRepository.findByProductoId(productoId));
    }

    @Transactional(readOnly = true)
    public List<ProduccionResponse> listarPorEstado(
            String estado
    ) {

        return respuestas(produccionRepository.findByEstado(estado));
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

        // Con bloqueo: dos cambios simultaneos a TERMINADO no pueden descargar insumos y sumar producto dos veces.
        Produccion produccion = produccionRepository.buscarParaActualizar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La producción no existe"));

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
                objectMapper.writeValueAsString(respuesta(produccion))
        );
        return respuesta(produccion);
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

        // DEF-23: la orden descarga, se verifica y se costea con la version con que se confirmo.
        Formula formula = versionService.formulaConfirmada(produccion);
        BigDecimal lotes = BigDecimal.valueOf(produccion.getCantidad());

        BigDecimal planificada = lotes.multiply(formula.getCantidadProduccion());
        BigDecimal real = obtenida == null ? planificada : obtenida;
        if (real.signum() < 0) {
            throw new SolicitudInvalidaException("La cantidad obtenida no puede ser negativa");
        }
        // Un error de captura (1 000 000 en una orden de 100) dejaba existencia falsa y una merma negativa.
        BigDecimal maxima = planificada.multiply(MAXIMO_OBTENIDO_SOBRE_PLANIFICADO);
        if (real.compareTo(maxima) > 0) {
            throw new SolicitudInvalidaException("La cantidad obtenida ("
                    + real.stripTrailingZeros().toPlainString() + ") no puede pasar del doble de lo planificado ("
                    + planificada.stripTrailingZeros().toPlainString() + "): máximo "
                    + maxima.stripTrailingZeros().toPlainString() + ".");
        }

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
            salida.setClase(MovimientoInventarioService.PRODUCCION);
            movimientoInventarioService.crear(salida);

            produccion.getDetalles().add(ProduccionDetalle.builder()
                    .produccion(produccion)
                    .materiaPrima(requerido.materiaPrima())
                    .cantidad(salida.getCantidad())
                    .build());
        }

        BigDecimal merma = planificada.subtract(real);
        produccion.setCantidadObtenida(real);
        produccion.setMermaProceso(merma);

        if (merma.signum() > 0) {
            // HU-21 (DD-06): entra lo planificado y sale la diferencia como merma de proceso, asi queda en el
            // kardex del producto. Su costo lo absorbe lo que si salio; si no salio nada, se pierde con la merma.
            entradaProducto(produccion, inventarioProducto, planificada, costoUnitario);
            MovimientoProductoRequest perdida = new MovimientoProductoRequest();
            perdida.setInventarioId(inventarioProducto.getId());
            perdida.setTipo(TipoMoviento.SALIDA.name());
            perdida.setClase(MovimientoInventarioService.MERMA_PROCESO);
            perdida.setCantidad(merma);
            perdida.setMotivo("Produccion #" + produccion.getId() + ": merma de proceso");
            perdida.setCostoInicial(real.signum() > 0 ? BigDecimal.ZERO : costoUnitario);
            movimientoInventarioService.crear(perdida);
        } else if (real.signum() > 0) {
            // Si salio de mas, el mismo costo se reparte entre mas unidades.
            BigDecimal costoReal = costoUnitario.multiply(planificada).divide(real, 4, RoundingMode.HALF_UP);
            entradaProducto(produccion, inventarioProducto, real, costoReal);
        }
        if (merma.signum() != 0) {
            logService.registrarCambio(TipoEvento.AJUSTE_INVENTARIO.name(),
                    "merma de proceso en la produccion " + produccion.getId() + " de "
                            + produccion.getProducto().getNombre(),
                    Map.of("planificada", planificada), Map.of("obtenida", real, "merma", merma));
        }
    }

    private void entradaProducto(Produccion produccion, InventarioProducto inventario, BigDecimal cantidad,
                                 BigDecimal costo) throws JsonProcessingException {

        MovimientoProductoRequest entrada = new MovimientoProductoRequest();
        entrada.setInventarioId(inventario.getId());
        entrada.setTipo(TipoMoviento.ENTRADA.name());
        entrada.setClase(MovimientoInventarioService.PRODUCCION);
        entrada.setCantidad(cantidad);
        entrada.setMotivo("Produccion #" + produccion.getId());
        entrada.setCostoInicial(costo);
        movimientoInventarioService.crear(entrada);
    }

    /** La respuesta con lo planificado segun la version con que se confirmo la orden (DEF-23). */
    private ProduccionResponse respuesta(Produccion produccion) {

        return respuesta(produccion, new HashMap<>());
    }

    private List<ProduccionResponse> respuestas(List<Produccion> producciones) {

        Map<String, BigDecimal> rendimientos = new HashMap<>();
        return producciones.stream().map(p -> respuesta(p, rendimientos)).toList();
    }

    private ProduccionResponse respuesta(Produccion produccion, Map<String, BigDecimal> rendimientos) {

        ProduccionResponse respuesta = produccionMapper.toResponse(produccion);
        if (produccion.getCantidadObtenida() != null && produccion.getMermaProceso() != null) {
            // Terminada: lo que se planifico al cerrarla.
            respuesta.setCantidadPlanificada(produccion.getCantidadObtenida().add(produccion.getMermaProceso()));
        } else if (produccion.getFormulaVersion() != null && produccion.getCantidad() != null) {
            BigDecimal porLote = rendimientos.computeIfAbsent(
                    produccion.getFormula().getId() + "/" + produccion.getFormulaVersion(),
                    clave -> versionService.rendimientoEnVersion(produccion.getFormula(), produccion.getFormulaVersion()));
            respuesta.setCantidadPlanificada(porLote == null ? null
                    : porLote.multiply(BigDecimal.valueOf(produccion.getCantidad())));
        }
        return respuesta;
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
