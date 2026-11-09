package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.config.AlcancePromocion;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;
import ues.edu.sv.panaderia.modelo.dto.request.LineaVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LineaCotizadaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ReglaDescartadaResponse;
import ues.edu.sv.panaderia.modelo.entity.Liquidacion;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.entity.Promocion;
import ues.edu.sv.panaderia.modelo.entity.PromocionCategoria;
import ues.edu.sv.panaderia.repository.ComboDetalleRepository;
import ues.edu.sv.panaderia.repository.PromocionCategoriaRepository;
import ues.edu.sv.panaderia.repository.ComboRepository;
import ues.edu.sv.panaderia.repository.EscalaPrecioRepository;
import ues.edu.sv.panaderia.repository.LiquidacionRepository;
import ues.edu.sv.panaderia.repository.ProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionProductoRepository;
import ues.edu.sv.panaderia.repository.PromocionRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Motor de promociones (DD-04: las promociones no se acumulan).
 *
 * <p>Evalua todas las reglas vigentes sobre la canasta completa. Cada regla produce una candidata
 * con un total a pagar; se aplica solo la que deja el menor total. Empate de total: gana la mayor
 * prioridad y, si persiste, la de menor id. Las candidatas que no ganan se informan con su motivo.</p>
 *
 * <p>Candidatas:</p>
 * <ul>
 *   <li>PROMOCION:id (individual o bloque). PORCENTAJE descuenta un porcentaje de la linea; MONTO
 *       descuenta el monto fijo por unidad. Aplica a todas las lineas de sus productos.</li>
 *   <li>COMBO:id. Se detecta cuando la canasta contiene todos sus productos en la cantidad requerida.
 *       Se aplica tantas veces como quepa; las unidades sobrantes van a precio normal.</li>
 *   <li>LIQUIDACION:id (HU-28). Porcentaje sobre las unidades que exceden el umbral, solo dentro de su horario.</li>
 *   <li>ESCALA:id. Una sola candidata que aplica, a cada producto con tramo alcanzado, el tramo de mayor
 *       cantidad minima &lt;= cantidad total del producto en la canasta. El id es el menor tramo aplicado.</li>
 * </ul>
 *
 * <p>Dinero: BigDecimal escala 2, HALF_UP al final de cada calculo. Ningun descuento deja la linea por debajo de 0.</p>
 */
@Service
@RequiredArgsConstructor
public class MotorPromocionesService {

    static final String TIPO_PORCENTAJE = "PORCENTAJE";
    static final String TIPO_MONTO = "MONTO";

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final ProductoRepository productoRepository;
    private final PromocionRepository promocionRepository;
    private final PromocionProductoRepository promocionProductoRepository;
    private final PromocionCategoriaRepository promocionCategoriaRepository;
    private final ComboRepository comboRepository;
    private final ComboDetalleRepository comboDetalleRepository;
    private final EscalaPrecioRepository escalaPrecioRepository;
    private final LiquidacionRepository liquidacionRepository;
    private final InventarioSucursalService inventarioSucursalService;
    private final Clock reloj;

    /** Cotiza una canasta con las reglas activas a la fecha local del establecimiento. No guarda nada. */
    @Transactional(readOnly = true)
    public CotizacionResponse cotizar(List<LineaVentaRequest> lineas) {

        return cotizar(lineas, reglasVigentes());
    }

    /**
     * Igual, con las reglas ya cargadas: quien ademas arma las sugerencias de la canasta las consulta una
     * sola vez (HU-32: la cotizacion de 20 lineas responde en menos de 500 ms).
     */
    @Transactional(readOnly = true)
    public CotizacionResponse cotizar(List<LineaVentaRequest> lineas, Reglas reglas) {

        Map<Integer, Integer> cantidades = new LinkedHashMap<>();
        for (LineaVentaRequest linea : lineas) {
            cantidades.merge(linea.getProductoId(), linea.getCantidad(), LineaVentaRequest::sumar);
        }

        // Toda la canasta en una sola consulta, no una por producto.
        Map<Integer, Producto> productos = productoRepository.findAllById(cantidades.keySet()).stream()
                .collect(Collectors.toMap(Producto::getId, p -> p, (a, b) -> a));

        Map<Integer, BigDecimal> precios = new LinkedHashMap<>();
        Map<Integer, Integer> categorias = new LinkedHashMap<>();
        Set<Integer> exentos = new HashSet<>();
        for (Integer productoId : cantidades.keySet()) {
            Producto producto = Optional.ofNullable(productos.get(productoId))
                    .orElseThrow(() -> new RecursoNoEncontradoException("El producto " + productoId + " no existe."));
            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new SolicitudInvalidaException(
                        "El producto '" + producto.getNombre() + "' no esta disponible.");
            }
            precios.put(productoId, producto.getPrecio());
            if (producto.getCategoria() != null) {
                categorias.put(productoId, producto.getCategoria().getId());
            }
            if (Boolean.TRUE.equals(producto.getExentoIva())) {
                exentos.add(productoId);
            }
        }

        CotizacionResponse cotizacion = calcular(cantidades, precios, categorias, reglas, LocalDate.now(reloj));
        // El motor no sabe de impuestos; solo marca las lineas exentas para que el IVA se calcule aparte.
        cotizacion.getLineas().forEach(l -> l.setExento(exentos.contains(l.getProductoId())));
        return cotizacion;
    }

    /** Reglas activas ahora; las liquidaciones ya filtradas por hora y existencia. */
    @Transactional(readOnly = true)
    public Reglas reglasVigentes() {

        Map<Integer, Set<Integer>> productosPorPromocion = promocionProductoRepository.findByPromocionActivoTrue()
                .stream()
                .collect(Collectors.groupingBy(
                        pp -> pp.getPromocion().getId(),
                        Collectors.mapping(pp -> pp.getProducto().getId(), Collectors.toSet())));

        List<Promocion> activas = promocionRepository.findByActivoTrue();
        Map<Integer, Set<Integer>> categoriasPorPromocion = activas.isEmpty() ? Map.of()
                : promocionCategoriaRepository.findByIdPromocionIdIn(activas.stream().map(Promocion::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(
                        PromocionCategoria::promocionId,
                        Collectors.mapping(PromocionCategoria::categoriaId, Collectors.toSet())));

        // El alcance no se materializa: TODOS y CATEGORIAS se resuelven contra cada producto al cotizar, de modo
        // que alcanzan tambien a los productos creados despues. Sin elementos, PRODUCTOS y CATEGORIAS no aplican.
        List<ReglaPromocion> promociones = activas.stream()
                .map(p -> {
                    AlcancePromocion alcance = p.getAlcance() == null ? AlcancePromocion.PRODUCTOS : p.getAlcance();
                    Set<Integer> productos = alcance == AlcancePromocion.PRODUCTOS
                            ? productosPorPromocion.getOrDefault(p.getId(), Set.of()) : Set.of();
                    Set<Integer> categorias = alcance == AlcancePromocion.CATEGORIAS
                            ? categoriasPorPromocion.getOrDefault(p.getId(), Set.of()) : Set.of();
                    if ((alcance == AlcancePromocion.PRODUCTOS && productos.isEmpty())
                            || (alcance == AlcancePromocion.CATEGORIAS && categorias.isEmpty())) {
                        return null;
                    }
                    return new ReglaPromocion(p.getId(), p.getTipo(), p.getValor(), p.getFechaInicio(),
                            p.getFechaFin(), p.getPrioridad() == null ? 0 : p.getPrioridad(),
                            alcance, categorias, productos);
                })
                .filter(java.util.Objects::nonNull)
                .toList();

        Map<Integer, Map<Integer, Integer>> detallesPorCombo = comboDetalleRepository.findByComboActivoTrue()
                .stream()
                .collect(Collectors.groupingBy(
                        d -> d.getCombo().getId(),
                        Collectors.toMap(d -> d.getProducto().getId(), d -> d.getCantidad(),
                                Integer::sum, LinkedHashMap::new)));

        List<ReglaCombo> combos = comboRepository.findByActivoTrue().stream()
                .filter(c -> detallesPorCombo.containsKey(c.getId()))
                .map(c -> new ReglaCombo(c.getId(), c.getPrecio(), detallesPorCombo.get(c.getId())))
                .toList();

        List<ReglaEscala> escalas = escalaPrecioRepository.findByActivoTrue().stream()
                .map(e -> new ReglaEscala(e.getId(), e.getProducto().getId(), e.getCantidadMinima(),
                        e.getPrecioUnitario()))
                .toList();

        LocalTime ahora = LocalTime.now(reloj);
        List<Liquidacion> activasLiquidacion = liquidacionRepository.findByActivoTrue();
        // Las existencias de todas las liquidaciones en una consulta; sin liquidaciones ni se consultan.
        Map<Integer, BigDecimal> existencias = activasLiquidacion.isEmpty() ? Map.of()
                : inventarioSucursalService.existenciasProductos();
        List<ReglaLiquidacion> liquidaciones = activasLiquidacion.stream()
                .map(l -> {
                    int sobrante = unidadesSobrantes(l, ahora,
                            existencias.getOrDefault(l.getProducto().getId(), BigDecimal.ZERO));
                    return sobrante <= 0 ? null : new ReglaLiquidacion(l.getId(), l.getProducto().getId(),
                            l.getPorcentaje(), l.getPrioridad() == null ? 0 : l.getPrioridad(), sobrante);
                })
                .filter(java.util.Objects::nonNull)
                .toList();

        return new Reglas(promociones, combos, escalas, liquidaciones);
    }

    /** Unidades a liquidar: lo que pasa del umbral, dentro del horario; 0 si no rige. */
    public static int unidadesSobrantes(Liquidacion liquidacion, LocalTime ahora, BigDecimal existencia) {

        if (!Boolean.TRUE.equals(liquidacion.getActivo())
                || ahora.isBefore(liquidacion.getHoraInicio()) || !ahora.isBefore(liquidacion.getHoraFin())) {
            return 0;
        }
        return Math.max(0, existencia.intValue() - liquidacion.getUmbral());
    }

    // ------------------------------------------------------------------
    // Nucleo puro: sin acceso a base de datos, testeable directamente.
    // ------------------------------------------------------------------

    /** Reglas vigentes ya cargadas. */
    public record Reglas(List<ReglaPromocion> promociones, List<ReglaCombo> combos, List<ReglaEscala> escalas,
                         List<ReglaLiquidacion> liquidaciones) {

        public Reglas {
            promociones = promociones == null ? List.of() : promociones;
            combos = combos == null ? List.of() : combos;
            escalas = escalas == null ? List.of() : escalas;
            liquidaciones = liquidaciones == null ? List.of() : liquidaciones;
        }

        public Reglas(List<ReglaPromocion> promociones, List<ReglaCombo> combos, List<ReglaEscala> escalas) {
            this(promociones, combos, escalas, List.of());
        }

        public static Reglas vacias() {
            return new Reglas(List.of(), List.of(), List.of());
        }
    }

    /** Liquidacion vigente: porcentaje sobre a lo sumo `unidades` del producto. */
    public record ReglaLiquidacion(Integer id, Integer productoId, BigDecimal porcentaje, int prioridad, int unidades) {
    }

    /**
     * Promocion con su alcance (HU-64): todos los productos, las categorias indicadas o los productos indicados.
     * Individual (1 producto) o bloque (varios) son casos de PRODUCTOS.
     */
    public record ReglaPromocion(Integer id, String tipo, BigDecimal valor, LocalDate inicio, LocalDate fin,
                                 int prioridad, AlcancePromocion alcance, Set<Integer> categoriaIds,
                                 Set<Integer> productoIds) {

        /** Promocion por productos especificos. */
        public ReglaPromocion(Integer id, String tipo, BigDecimal valor, LocalDate inicio, LocalDate fin,
                              int prioridad, Set<Integer> productoIds) {
            this(id, tipo, valor, inicio, fin, prioridad, AlcancePromocion.PRODUCTOS, Set.of(), productoIds);
        }

        /** Si la promocion alcanza al producto, dada la categoria a la que pertenece hoy. */
        boolean alcanza(Integer productoId, Integer categoriaId) {
            return switch (alcance) {
                case TODOS -> true;
                case CATEGORIAS -> categoriaId != null && categoriaIds.contains(categoriaId);
                case PRODUCTOS -> productoIds.contains(productoId);
            };
        }

        boolean vigente(LocalDate hoy) {
            return !hoy.isBefore(inicio) && !hoy.isAfter(fin);
        }
    }

    /** Combo: cantidad requerida de cada producto y precio conjunto. */
    public record ReglaCombo(Integer id, BigDecimal precio, Map<Integer, Integer> cantidadPorProducto) {
    }

    /** Tramo de mayoreo de un producto. */
    public record ReglaEscala(Integer id, Integer productoId, Integer cantidadMinima, BigDecimal precioUnitario) {
    }

    /** Descuento que una candidata aporta a una linea, con la regla que lo origina. */
    record Aporte(BigDecimal monto, String regla) {
    }

    /** Una regla evaluada sobre la canasta completa. */
    record Candidata(String regla, int prioridad, int idOrden, Map<Integer, Aporte> aportes, BigDecimal total) {

        static Candidata de(String regla, int prioridad, int idOrden, Map<Integer, Aporte> aportes,
                            BigDecimal subtotal) {
            if (aportes.isEmpty()) {
                return null;
            }
            BigDecimal descuento = aportes.values().stream()
                    .map(Aporte::monto)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new Candidata(regla, prioridad, idOrden, aportes, subtotal.subtract(descuento));
        }
    }

    static CotizacionResponse calcular(Map<Integer, Integer> cantidades, Map<Integer, BigDecimal> precios,
                                       Reglas reglas, LocalDate hoy) {
        return calcular(cantidades, precios, Map.of(), reglas, hoy);
    }

    /** `categorias`: categoria actual de cada producto de la canasta, para las promociones por categoria. */
    static CotizacionResponse calcular(Map<Integer, Integer> cantidades, Map<Integer, BigDecimal> precios,
                                       Map<Integer, Integer> categorias, Reglas reglas, LocalDate hoy) {

        Map<Integer, BigDecimal> brutoPorProducto = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> linea : cantidades.entrySet()) {
            brutoPorProducto.put(linea.getKey(), importe(precios.get(linea.getKey()), linea.getValue()));
        }
        BigDecimal subtotal = brutoPorProducto.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Candidata> candidatas = new ArrayList<>();
        for (ReglaPromocion promocion : reglas.promociones()) {
            if (promocion.vigente(hoy)) {
                candidatas.add(candidataPromocion(promocion, cantidades, categorias, brutoPorProducto, subtotal));
            }
        }
        for (ReglaCombo combo : reglas.combos()) {
            candidatas.add(candidataCombo(combo, cantidades, precios, brutoPorProducto, subtotal));
        }
        for (ReglaLiquidacion liquidacion : reglas.liquidaciones()) {
            candidatas.add(candidataLiquidacion(liquidacion, cantidades, precios, brutoPorProducto, subtotal));
        }
        candidatas.add(candidataEscala(reglas.escalas(), cantidades, brutoPorProducto, subtotal));

        List<Candidata> ordenadas = candidatas.stream()
                .filter(c -> c != null)
                .sorted(Comparator.comparing(Candidata::total)
                        .thenComparing(Candidata::prioridad, Comparator.reverseOrder())
                        .thenComparingInt(Candidata::idOrden)
                        .thenComparing(Candidata::regla))
                .toList();

        Candidata ganadora = ordenadas.isEmpty() ? null : ordenadas.get(0);
        Map<Integer, Aporte> aplicados = ganadora == null ? Map.of() : ganadora.aportes();

        List<LineaCotizadaResponse> lineas = new ArrayList<>();
        BigDecimal descuentoTotal = BigDecimal.ZERO;
        for (Map.Entry<Integer, Integer> linea : cantidades.entrySet()) {
            Integer productoId = linea.getKey();
            BigDecimal bruto = brutoPorProducto.get(productoId);
            Aporte aporte = aplicados.get(productoId);
            BigDecimal descuento = aporte == null ? BigDecimal.ZERO : aporte.monto();
            descuentoTotal = descuentoTotal.add(descuento);
            BigDecimal totalLinea = bruto.subtract(descuento);
            // Defensa en profundidad: ninguna linea (ni el total, que es su suma) puede salir negativa.
            if (totalLinea.signum() < 0) {
                throw new SolicitudInvalidaException("No se puede cotizar: el total de la canasta no puede ser negativo.");
            }
            lineas.add(LineaCotizadaResponse.builder()
                    .productoId(productoId)
                    .cantidad(linea.getValue())
                    .precioUnitario(precios.get(productoId))
                    .subtotal(bruto)
                    .descuento(descuento)
                    .total(totalLinea)
                    .regla(aporte == null ? null : aporte.regla())
                    .exento(false)
                    .build());
        }

        List<ReglaDescartadaResponse> descartadas = new ArrayList<>();
        for (Candidata candidata : ordenadas.subList(ganadora == null ? 0 : 1, ordenadas.size())) {
            descartadas.add(ReglaDescartadaResponse.builder()
                    .regla(candidata.regla())
                    .total(candidata.total())
                    .motivo(motivoDescarte(candidata, ganadora))
                    .build());
        }

        return CotizacionResponse.builder()
                .lineas(lineas)
                .subtotal(subtotal)
                .descuento(descuentoTotal)
                .total(subtotal.subtract(descuentoTotal))
                .ahorro(descuentoTotal)
                .reglaAplicada(ganadora == null ? null : ganadora.regla())
                .descartadas(descartadas)
                .build();
    }

    private static Candidata candidataPromocion(ReglaPromocion promocion, Map<Integer, Integer> cantidades,
                                                Map<Integer, Integer> categorias,
                                                Map<Integer, BigDecimal> bruto, BigDecimal subtotal) {

        Map<Integer, Aporte> aportes = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> linea : cantidades.entrySet()) {
            Integer productoId = linea.getKey();
            if (!promocion.alcanza(productoId, categorias.get(productoId))) {
                continue;
            }
            BigDecimal lineaBruta = bruto.get(productoId);
            BigDecimal monto = montoPromocion(promocion, lineaBruta, linea.getValue());
            if (monto.signum() > 0) {
                aportes.put(productoId, new Aporte(monto, etiquetaPromocion(promocion)));
            }
        }
        return Candidata.de(etiquetaPromocion(promocion), promocion.prioridad(), promocion.id(), aportes, subtotal);
    }

    private static BigDecimal montoPromocion(ReglaPromocion promocion, BigDecimal lineaBruta, int cantidad) {

        BigDecimal monto;
        if (TIPO_PORCENTAJE.equals(promocion.tipo())) {
            monto = lineaBruta.multiply(promocion.valor()).divide(CIEN, 2, RoundingMode.HALF_UP);
        } else if (TIPO_MONTO.equals(promocion.tipo())) {
            monto = promocion.valor().multiply(BigDecimal.valueOf(cantidad));
        } else {
            return BigDecimal.ZERO;
        }
        return monto.setScale(2, RoundingMode.HALF_UP).max(BigDecimal.ZERO).min(lineaBruta);
    }

    private static Candidata candidataCombo(ReglaCombo combo, Map<Integer, Integer> cantidades,
                                            Map<Integer, BigDecimal> precios, Map<Integer, BigDecimal> bruto,
                                            BigDecimal subtotal) {

        int veces = Integer.MAX_VALUE;
        for (Map.Entry<Integer, Integer> requerido : combo.cantidadPorProducto().entrySet()) {
            int disponible = cantidades.getOrDefault(requerido.getKey(), 0);
            veces = Math.min(veces, disponible / requerido.getValue());
        }
        if (veces <= 0) {
            return null;
        }

        Map<Integer, BigDecimal> normalConsumido = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> requerido : combo.cantidadPorProducto().entrySet()) {
            int unidades = requerido.getValue() * veces;
            normalConsumido.put(requerido.getKey(), importe(precios.get(requerido.getKey()), unidades));
        }
        BigDecimal normalTotal = normalConsumido.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal ahorro = normalTotal.subtract(combo.precio().multiply(BigDecimal.valueOf(veces)))
                .setScale(2, RoundingMode.HALF_UP);
        if (ahorro.signum() <= 0) {
            return null;
        }

        // El reparto es proporcional al precio normal de cada producto; el de mayor importe absorbe el redondeo.
        Integer mayor = normalConsumido.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElseThrow();

        String etiqueta = "COMBO:" + combo.id();
        Map<Integer, Aporte> aportes = new LinkedHashMap<>();
        BigDecimal repartido = BigDecimal.ZERO;
        for (Map.Entry<Integer, BigDecimal> parte : normalConsumido.entrySet()) {
            if (parte.getKey().equals(mayor)) {
                continue;
            }
            BigDecimal monto = ahorro.multiply(parte.getValue()).divide(normalTotal, 2, RoundingMode.HALF_UP);
            repartido = repartido.add(monto);
            agregarAporte(aportes, parte.getKey(), monto, etiqueta, bruto);
        }
        agregarAporte(aportes, mayor, ahorro.subtract(repartido), etiqueta, bruto);

        return Candidata.de(etiqueta, 0, combo.id(), aportes, subtotal);
    }

    private static void agregarAporte(Map<Integer, Aporte> aportes, Integer productoId, BigDecimal monto,
                                      String etiqueta, Map<Integer, BigDecimal> bruto) {
        BigDecimal limitado = monto.max(BigDecimal.ZERO).min(bruto.get(productoId));
        if (limitado.signum() > 0) {
            aportes.put(productoId, new Aporte(limitado, etiqueta));
        }
    }

    private static Candidata candidataLiquidacion(ReglaLiquidacion liquidacion, Map<Integer, Integer> cantidades,
                                                  Map<Integer, BigDecimal> precios, Map<Integer, BigDecimal> bruto,
                                                  BigDecimal subtotal) {

        Integer cantidad = cantidades.get(liquidacion.productoId());
        if (cantidad == null) {
            return null;
        }
        int unidades = Math.min(cantidad, liquidacion.unidades());
        BigDecimal monto = importe(precios.get(liquidacion.productoId()), unidades)
                .multiply(liquidacion.porcentaje()).divide(CIEN, 2, RoundingMode.HALF_UP);

        String etiqueta = "LIQUIDACION:" + liquidacion.id();
        Map<Integer, Aporte> aportes = new LinkedHashMap<>();
        agregarAporte(aportes, liquidacion.productoId(), monto, etiqueta, bruto);
        return Candidata.de(etiqueta, liquidacion.prioridad(), liquidacion.id(), aportes, subtotal);
    }

    private static Candidata candidataEscala(List<ReglaEscala> escalas, Map<Integer, Integer> cantidades,
                                             Map<Integer, BigDecimal> bruto, BigDecimal subtotal) {

        Map<Integer, List<ReglaEscala>> tramosPorProducto = escalas.stream()
                .collect(Collectors.groupingBy(ReglaEscala::productoId));

        Map<Integer, Aporte> aportes = new LinkedHashMap<>();
        int idMenor = Integer.MAX_VALUE;
        for (Map.Entry<Integer, Integer> linea : cantidades.entrySet()) {
            Integer productoId = linea.getKey();
            int cantidad = linea.getValue();
            Optional<ReglaEscala> tramo = tramosPorProducto.getOrDefault(productoId, List.of()).stream()
                    .filter(t -> t.cantidadMinima() <= cantidad)
                    .max(Comparator.comparingInt(ReglaEscala::cantidadMinima));
            if (tramo.isEmpty()) {
                continue;
            }
            BigDecimal lineaBruta = bruto.get(productoId);
            BigDecimal pagar = importe(tramo.get().precioUnitario(), cantidad);
            BigDecimal monto = lineaBruta.subtract(pagar).setScale(2, RoundingMode.HALF_UP);
            if (monto.signum() > 0) {
                aportes.put(productoId, new Aporte(monto.min(lineaBruta), "ESCALA:" + tramo.get().id()));
                idMenor = Math.min(idMenor, tramo.get().id());
            }
        }
        if (aportes.isEmpty()) {
            return null;
        }
        return Candidata.de("ESCALA:" + idMenor, 0, idMenor, aportes, subtotal);
    }

    private static String etiquetaPromocion(ReglaPromocion promocion) {
        return "PROMOCION:" + promocion.id();
    }

    private static String motivoDescarte(Candidata descartada, Candidata ganadora) {

        int comparacion = descartada.total().compareTo(ganadora.total());
        if (comparacion > 0) {
            return "Deja un total mayor ($" + descartada.total() + ") que la regla aplicada ($"
                    + ganadora.total() + ")";
        }
        if (descartada.prioridad() < ganadora.prioridad()) {
            return "Empate en total; la regla aplicada tiene mayor prioridad";
        }
        return "Empate en total y prioridad; la regla aplicada fue creada antes";
    }

    private static BigDecimal importe(BigDecimal precio, int cantidad) {
        return precio.multiply(BigDecimal.valueOf(cantidad)).setScale(2, RoundingMode.HALF_UP);
    }
}
