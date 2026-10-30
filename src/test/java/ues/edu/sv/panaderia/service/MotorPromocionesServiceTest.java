package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.config.AlcancePromocion;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LineaCotizadaResponse;
import ues.edu.sv.panaderia.service.MotorPromocionesService.Reglas;
import ues.edu.sv.panaderia.service.MotorPromocionesService.ReglaCombo;
import ues.edu.sv.panaderia.service.MotorPromocionesService.ReglaEscala;
import ues.edu.sv.panaderia.service.MotorPromocionesService.ReglaPromocion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tabla de decision DD-04: las promociones no se acumulan; gana el menor total. */
class MotorPromocionesServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 10, 10);
    private static final LocalDate INICIO = LocalDate.of(2026, 10, 1);
    private static final LocalDate FIN = LocalDate.of(2026, 10, 31);

    private static Map<Integer, Integer> canasta(int... productoYCantidad) {
        Map<Integer, Integer> mapa = new LinkedHashMap<>();
        for (int i = 0; i < productoYCantidad.length; i += 2) {
            mapa.put(productoYCantidad[i], productoYCantidad[i + 1]);
        }
        return mapa;
    }

    private static Map<Integer, BigDecimal> precios(String... precioPorProducto) {
        Map<Integer, BigDecimal> mapa = new LinkedHashMap<>();
        for (int i = 0; i < precioPorProducto.length; i++) {
            mapa.put(i + 1, new BigDecimal(precioPorProducto[i]));
        }
        return mapa;
    }

    private static ReglaPromocion promo(int id, String tipo, String valor, int prioridad, Integer... productos) {
        return new ReglaPromocion(id, tipo, new BigDecimal(valor), INICIO, FIN, prioridad, Set.of(productos));
    }

    private static Reglas reglas(List<ReglaPromocion> promociones, List<ReglaCombo> combos,
                                 List<ReglaEscala> escalas) {
        return new Reglas(promociones, combos, escalas);
    }

    private static LineaCotizadaResponse linea(CotizacionResponse cotizacion, int productoId) {
        return cotizacion.getLineas().stream()
                .filter(l -> l.getProductoId() == productoId)
                .findFirst()
                .orElseThrow();
    }

    private static void assertDinero(String esperado, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperado).compareTo(real), "esperado " + esperado + " pero fue " + real);
    }

    @Test
    @DisplayName("descuento individual en porcentaje")
    void individualPorcentaje() {
        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 4), precios("2.00"),
                reglas(List.of(promo(1, "PORCENTAJE", "25", 0, 1)), List.of(), List.of()), HOY);

        assertDinero("8.00", c.getSubtotal());
        assertDinero("2.00", c.getDescuento());
        assertDinero("6.00", c.getTotal());
        assertEquals("PROMOCION:1", c.getReglaAplicada());
        assertEquals("PROMOCION:1", linea(c, 1).getRegla());
    }

    @Test
    @DisplayName("descuento individual de monto fijo por unidad")
    void individualMonto() {
        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 3), precios("2.00"),
                reglas(List.of(promo(1, "MONTO", "0.50", 0, 1)), List.of(), List.of()), HOY);

        assertDinero("1.50", c.getDescuento());
        assertDinero("4.50", c.getTotal());
    }

    @Test
    @DisplayName("el monto fijo nunca deja el precio de la linea por debajo de cero")
    void montoNoBajaDeCero() {
        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1), precios("2.00"),
                reglas(List.of(promo(1, "MONTO", "5.00", 0, 1)), List.of(), List.of()), HOY);

        assertDinero("2.00", c.getDescuento());
        assertDinero("0.00", c.getTotal());
        assertDinero("0.00", linea(c, 1).getTotal());
    }

    @Test
    @DisplayName("fuera de vigencia no aplica, ni vencida ni programada a futuro")
    void fueraDeVigenciaNoAplica() {
        ReglaPromocion futura = new ReglaPromocion(1, "PORCENTAJE", new BigDecimal("50"),
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 0, Set.of(1));
        ReglaPromocion vencida = new ReglaPromocion(2, "PORCENTAJE", new BigDecimal("50"),
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 10, 9), 0, Set.of(1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 2), precios("4.00"),
                reglas(List.of(futura, vencida), List.of(), List.of()), HOY);

        assertNull(c.getReglaAplicada());
        assertDinero("0.00", c.getDescuento());
        assertTrue(c.getDescartadas().isEmpty());
    }

    @Test
    @DisplayName("la promocion programada se aplica el primer dia de su vigencia")
    void programadaSeActivaSola() {
        ReglaPromocion temporada = new ReglaPromocion(1, "PORCENTAJE", new BigDecimal("10"),
                LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 31), 0, Set.of(1));

        CotizacionResponse hoy = MotorPromocionesService.calcular(canasta(1, 1), precios("10.00"),
                reglas(List.of(temporada), List.of(), List.of()), LocalDate.of(2026, 10, 10));
        CotizacionResponse antes = MotorPromocionesService.calcular(canasta(1, 1), precios("10.00"),
                reglas(List.of(temporada), List.of(), List.of()), LocalDate.of(2026, 10, 9));

        assertEquals("PROMOCION:1", hoy.getReglaAplicada());
        assertNull(antes.getReglaAplicada());
    }

    @Test
    @DisplayName("bloque aplica el descuento a todas las lineas de sus productos")
    void bloqueVariosProductos() {
        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 2, 2, 1), precios("2.00", "5.00"),
                reglas(List.of(promo(1, "PORCENTAJE", "10", 0, 1, 2)), List.of(), List.of()), HOY);

        assertDinero("0.40", linea(c, 1).getDescuento());
        assertDinero("0.50", linea(c, 2).getDescuento());
        assertDinero("9.00", c.getSubtotal());
        assertDinero("8.10", c.getTotal());
    }

    @Test
    @DisplayName("producto en dos grupos: gana el grupo con el menor total")
    void productoEnDosGruposGanaMenorTotal() {
        ReglaPromocion grupoA = promo(1, "PORCENTAJE", "10", 0, 1);
        ReglaPromocion grupoB = promo(2, "PORCENTAJE", "20", 0, 1, 2);

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1, 2, 1), precios("10.00", "10.00"),
                reglas(List.of(grupoA, grupoB), List.of(), List.of()), HOY);

        assertEquals("PROMOCION:2", c.getReglaAplicada());
        assertDinero("16.00", c.getTotal());
        assertEquals(1, c.getDescartadas().size());
        assertEquals("PROMOCION:1", c.getDescartadas().get(0).getRegla());
        assertTrue(c.getDescartadas().get(0).getMotivo().contains("total mayor"));
    }

    @Test
    @DisplayName("combo se detecta con la canasta completa y reparte el ahorro entre sus lineas")
    void comboDetectadoCanastaCompleta() {
        ReglaCombo combo = new ReglaCombo(9, new BigDecimal("5.00"), Map.of(1, 1, 2, 1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1, 2, 1), precios("4.00", "3.00"),
                reglas(List.of(), List.of(combo), List.of()), HOY);

        assertEquals("COMBO:9", c.getReglaAplicada());
        assertDinero("7.00", c.getSubtotal());
        assertDinero("5.00", c.getTotal());
        assertDinero("2.00", c.getDescuento());
        assertEquals("COMBO:9", linea(c, 1).getRegla());
        assertEquals("COMBO:9", linea(c, 2).getRegla());
    }

    @Test
    @DisplayName("combo no se detecta si falta un producto")
    void comboNoDetectadoSinTodosLosProductos() {
        ReglaCombo combo = new ReglaCombo(9, new BigDecimal("5.00"), Map.of(1, 1, 2, 1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 3), precios("4.00", "3.00"),
                reglas(List.of(), List.of(combo), List.of()), HOY);

        assertNull(c.getReglaAplicada());
        assertDinero("12.00", c.getTotal());
    }

    @Test
    @DisplayName("combo se aplica dos veces con cantidades dobles")
    void comboDosVeces() {
        ReglaCombo combo = new ReglaCombo(9, new BigDecimal("5.00"), Map.of(1, 1, 2, 1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 2, 2, 2), precios("4.00", "3.00"),
                reglas(List.of(), List.of(combo), List.of()), HOY);

        assertDinero("14.00", c.getSubtotal());
        assertDinero("4.00", c.getDescuento());
        assertDinero("10.00", c.getTotal());
    }

    @Test
    @DisplayName("combo con unidades sobrantes: el sobrante va a precio normal")
    void comboConSobrantes() {
        ReglaCombo combo = new ReglaCombo(9, new BigDecimal("5.00"), Map.of(1, 1, 2, 1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 3, 2, 2), precios("4.00", "3.00"),
                reglas(List.of(), List.of(combo), List.of()), HOY);

        // Dos combos consumen 2 unidades de cada producto; la unidad sobrante de producto 1 va a precio normal.
        assertDinero("18.00", c.getSubtotal());
        assertDinero("4.00", c.getDescuento());
        assertDinero("14.00", c.getTotal());
    }

    @Test
    @DisplayName("escala usa el tramo segun la cantidad total del producto")
    void escalaPorCantidadTotal() {
        List<ReglaEscala> escalas = List.of(
                new ReglaEscala(1, 1, 3, new BigDecimal("3.00")),
                new ReglaEscala(2, 1, 6, new BigDecimal("2.50")));

        CotizacionResponse c4 = MotorPromocionesService.calcular(canasta(1, 4), precios("4.00"),
                reglas(List.of(), List.of(), escalas), HOY);
        CotizacionResponse c7 = MotorPromocionesService.calcular(canasta(1, 7), precios("4.00"),
                reglas(List.of(), List.of(), escalas), HOY);

        assertEquals("ESCALA:1", c4.getReglaAplicada());
        assertDinero("12.00", c4.getTotal());
        assertEquals("ESCALA:2", c7.getReglaAplicada());
        assertDinero("17.50", c7.getTotal());
    }

    @Test
    @DisplayName("sin tramo alcanzado la escala no aplica")
    void escalaSinTramoAlcanzado() {
        List<ReglaEscala> escalas = List.of(new ReglaEscala(1, 1, 3, new BigDecimal("3.00")));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 2), precios("4.00"),
                reglas(List.of(), List.of(), escalas), HOY);

        assertNull(c.getReglaAplicada());
        assertDinero("8.00", c.getTotal());
    }

    @Test
    @DisplayName("conflicto combo vs escala: gana el menor total")
    void comboVsEscalaGanaMenorTotal() {
        ReglaCombo combo = new ReglaCombo(9, new BigDecimal("5.00"), Map.of(1, 1, 2, 1));
        List<ReglaEscala> escalas = List.of(new ReglaEscala(4, 1, 1, new BigDecimal("1.00")));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1, 2, 1), precios("4.00", "3.00"),
                reglas(List.of(), List.of(combo), escalas), HOY);

        // Escala: 1.00 + 3.00 = 4.00 ; combo: 5.00
        assertEquals("ESCALA:4", c.getReglaAplicada());
        assertDinero("4.00", c.getTotal());
        assertEquals("Deja un total mayor ($5.00) que la regla aplicada ($4.00)",
                c.getDescartadas().get(0).getMotivo());
    }

    @Test
    @DisplayName("empate de total: gana la mayor prioridad")
    void empateGanaPrioridad() {
        // Promocion con prioridad 5 y combo con prioridad 0, ambos dejan 5.00
        ReglaPromocion promo = promo(7, "PORCENTAJE", "50", 5, 1);
        ReglaCombo combo = new ReglaCombo(2, new BigDecimal("5.00"), Map.of(1, 1, 2, 1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1, 2, 1), precios("4.00", "3.00"),
                reglas(List.of(promo), List.of(combo), List.of()), HOY);

        assertEquals("PROMOCION:7", c.getReglaAplicada());
        assertDinero("5.00", c.getTotal());
        assertEquals("COMBO:2", c.getDescartadas().get(0).getRegla());
        assertTrue(c.getDescartadas().get(0).getMotivo().contains("prioridad"));
    }

    @Test
    @DisplayName("empate de total y prioridad: gana la regla de menor id")
    void empateGanaMenorId() {
        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1), precios("4.00"),
                reglas(List.of(promo(12, "PORCENTAJE", "25", 0, 1), promo(3, "PORCENTAJE", "25", 0, 1)),
                        List.of(), List.of()), HOY);

        assertEquals("PROMOCION:3", c.getReglaAplicada());
        assertEquals("PROMOCION:12", c.getDescartadas().get(0).getRegla());
        assertTrue(c.getDescartadas().get(0).getMotivo().contains("creada antes"));
    }

    @Test
    @DisplayName("el ahorro del combo se reparte entre sus lineas y la suma cuadra con el descuento total")
    void sumaDeLineasCuadra() {
        ReglaCombo combo = new ReglaCombo(9, new BigDecimal("9.00"), Map.of(1, 1, 2, 1, 3, 1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1, 2, 1, 3, 1),
                precios("3.33", "3.33", "3.34"), reglas(List.of(), List.of(combo), List.of()), HOY);

        BigDecimal sumaLineas = c.getLineas().stream()
                .map(LineaCotizadaResponse::getDescuento)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertDinero("1.00", c.getDescuento());
        assertDinero(c.getDescuento().toPlainString(), sumaLineas);
        assertDinero("9.00", c.getTotal());
    }

    // ---------------- HU-64: alcance de la promocion ----------------

    private static ReglaPromocion promoAlcance(int id, AlcancePromocion alcance, String valor, int prioridad,
                                               Set<Integer> categorias, Set<Integer> productos) {
        return new ReglaPromocion(id, "PORCENTAJE", new BigDecimal(valor), INICIO, FIN, prioridad, alcance,
                categorias, productos);
    }

    private static Map<Integer, Integer> categoriasDe(int... productoYCategoria) {
        return canasta(productoYCategoria);
    }

    @Test
    @DisplayName("alcance TODOS: descuenta todas las lineas, aunque el producto sea nuevo y no este en ninguna lista")
    void alcanceTodos() {
        ReglaPromocion todos = promoAlcance(1, AlcancePromocion.TODOS, "10", 0, Set.of(), Set.of());

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 2, 2, 1), precios("2.00", "5.00"),
                categoriasDe(1, 10, 2, 20), reglas(List.of(todos), List.of(), List.of()), HOY);

        assertDinero("9.00", c.getSubtotal());
        assertDinero("0.90", c.getDescuento());
        assertEquals("PROMOCION:1", linea(c, 1).getRegla());
        assertEquals("PROMOCION:1", linea(c, 2).getRegla());
    }

    @Test
    @DisplayName("alcance CATEGORIAS: solo los productos de las categorias elegidas")
    void alcanceCategorias() {
        ReglaPromocion postres = promoAlcance(2, AlcancePromocion.CATEGORIAS, "50", 0, Set.of(10), Set.of());

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 2, 2, 1, 3, 1),
                precios("2.00", "5.00", "1.00"), categoriasDe(1, 10, 2, 20, 3, 10),
                reglas(List.of(postres), List.of(), List.of()), HOY);

        assertDinero("2.00", linea(c, 1).getDescuento());
        assertDinero("0.00", linea(c, 2).getDescuento());
        assertNull(linea(c, 2).getRegla());
        assertDinero("0.50", linea(c, 3).getDescuento());
        assertDinero("2.50", c.getDescuento());
    }

    @Test
    @DisplayName("alcance CATEGORIAS: un producto creado despues en la categoria alcanzada tambien recibe el descuento")
    void categoriaAlcanzaProductosNuevos() {
        ReglaPromocion postres = promoAlcance(2, AlcancePromocion.CATEGORIAS, "20", 0, Set.of(10), Set.of());
        Reglas reglas = reglas(List.of(postres), List.of(), List.of());

        // El producto 99 no existia cuando se creo la promocion: no esta en ninguna lista, solo en la categoria 10.
        CotizacionResponse nuevo = MotorPromocionesService.calcular(canasta(99, 1), Map.of(99, new BigDecimal("4.00")),
                categoriasDe(99, 10), reglas, HOY);
        CotizacionResponse otraCategoria = MotorPromocionesService.calcular(canasta(98, 1),
                Map.of(98, new BigDecimal("4.00")), categoriasDe(98, 30), reglas, HOY);

        assertDinero("0.80", nuevo.getDescuento());
        assertDinero("0.00", otraCategoria.getDescuento());
    }

    @Test
    @DisplayName("alcance PRODUCTOS: solo los productos elegidos, aunque compartan categoria con otros")
    void alcanceProductos() {
        ReglaPromocion elegidos = promoAlcance(3, AlcancePromocion.PRODUCTOS, "10", 0, Set.of(), Set.of(1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1, 2, 1), precios("2.00", "5.00"),
                categoriasDe(1, 10, 2, 10), reglas(List.of(elegidos), List.of(), List.of()), HOY);

        assertDinero("0.20", linea(c, 1).getDescuento());
        assertDinero("0.00", linea(c, 2).getDescuento());
    }

    @Test
    @DisplayName("sin informacion de categoria una promocion por categoria no aplica, y por productos sigue igual")
    void sinCategoriaConocida() {
        ReglaPromocion postres = promoAlcance(2, AlcancePromocion.CATEGORIAS, "50", 0, Set.of(10), Set.of());

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1), precios("2.00"),
                reglas(List.of(postres), List.of(), List.of()), HOY);

        assertNull(c.getReglaAplicada());
    }

    @Test
    @DisplayName("alcances distintos no se acumulan sobre una linea: gana la combinacion mas conveniente")
    void alcancesNoSeAcumulan() {
        ReglaPromocion todos = promoAlcance(1, AlcancePromocion.TODOS, "10", 0, Set.of(), Set.of());
        ReglaPromocion postres = promoAlcance(2, AlcancePromocion.CATEGORIAS, "30", 0, Set.of(10), Set.of());
        ReglaPromocion elegido = promoAlcance(3, AlcancePromocion.PRODUCTOS, "20", 0, Set.of(), Set.of(1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1, 2, 1), precios("10.00", "10.00"),
                categoriasDe(1, 10, 2, 20), reglas(List.of(todos, postres, elegido), List.of(), List.of()), HOY);

        // Por separado: TODOS 2.00, CATEGORIAS 3.00 (solo producto 1), PRODUCTOS 2.00 (solo producto 1).
        assertEquals("PROMOCION:2", c.getReglaAplicada());
        assertDinero("3.00", c.getDescuento());
        assertDinero("0.00", linea(c, 2).getDescuento());
        assertEquals(2, c.getDescartadas().size());
    }

    @Test
    @DisplayName("en empate de total entre alcances gana la mayor prioridad")
    void empateEntreAlcancesUsaPrioridad() {
        ReglaPromocion todos = promoAlcance(1, AlcancePromocion.TODOS, "10", 5, Set.of(), Set.of());
        ReglaPromocion elegido = promoAlcance(2, AlcancePromocion.PRODUCTOS, "10", 1, Set.of(), Set.of(1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1), precios("10.00"),
                categoriasDe(1, 10), reglas(List.of(todos, elegido), List.of(), List.of()), HOY);

        assertEquals("PROMOCION:1", c.getReglaAplicada());
    }

    @Test
    @DisplayName("una promocion por categoria convive con un combo y gana la mas barata")
    void categoriaYCombo() {
        ReglaPromocion postres = promoAlcance(2, AlcancePromocion.CATEGORIAS, "10", 0, Set.of(10), Set.of());
        ReglaCombo combo = new ReglaCombo(7, new BigDecimal("8.00"), Map.of(1, 1, 2, 1));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1, 2, 1), precios("5.00", "5.00"),
                categoriasDe(1, 10, 2, 10), reglas(List.of(postres), List.of(combo), List.of()), HOY);

        assertEquals("COMBO:7", c.getReglaAplicada());
        assertDinero("8.00", c.getTotal());
    }

    @Test
    @DisplayName("la vigencia sigue aplicando con cualquier alcance")
    void vigenciaConAlcance() {
        ReglaPromocion vencida = new ReglaPromocion(1, "PORCENTAJE", new BigDecimal("10"), INICIO, FIN, 0,
                AlcancePromocion.TODOS, Set.of(), Set.of());

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 1), precios("10.00"),
                categoriasDe(1, 10), reglas(List.of(vencida), List.of(), List.of()), LocalDate.of(2026, 11, 2));

        assertNull(c.getReglaAplicada());
    }

    @Test
    @DisplayName("HU-28: la liquidacion descuenta solo las unidades sobre el umbral")
    void liquidacionSoloSobrante() {
        Reglas conLiquidacion = new Reglas(List.of(), List.of(), List.of(),
                List.of(new MotorPromocionesService.ReglaLiquidacion(4, 1, new BigDecimal("50"), 0, 3)));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 5), precios("1.00"), conLiquidacion, HOY);

        assertEquals("LIQUIDACION:4", linea(c, 1).getRegla());
        assertDinero("1.50", linea(c, 1).getDescuento()); // 3 de 5 unidades al 50 %
    }

    @Test
    @DisplayName("HU-28: la liquidacion rige dentro del horario y con existencia sobre el umbral")
    void liquidacionVigencia() {
        ues.edu.sv.panaderia.modelo.entity.Liquidacion l = ues.edu.sv.panaderia.modelo.entity.Liquidacion.builder()
                .umbral(10).horaInicio(java.time.LocalTime.of(17, 0)).horaFin(java.time.LocalTime.of(20, 0))
                .porcentaje(new BigDecimal("30")).build();

        assertEquals(0, MotorPromocionesService.unidadesSobrantes(l, java.time.LocalTime.of(16, 59), new BigDecimal("25")));
        assertEquals(15, MotorPromocionesService.unidadesSobrantes(l, java.time.LocalTime.of(18, 0), new BigDecimal("25")));
        assertEquals(0, MotorPromocionesService.unidadesSobrantes(l, java.time.LocalTime.of(18, 0), new BigDecimal("8")));
        assertEquals(0, MotorPromocionesService.unidadesSobrantes(l, java.time.LocalTime.of(20, 0), new BigDecimal("25")));
    }

    @Test
    @DisplayName("HU-28: compite con las demas reglas y gana la que deja menor total")
    void liquidacionCompite() {
        Reglas reglas = new Reglas(List.of(promo(1, "PORCENTAJE", "10", 0, 1)), List.of(), List.of(),
                List.of(new MotorPromocionesService.ReglaLiquidacion(4, 1, new BigDecimal("50"), 0, 1)));

        CotizacionResponse c = MotorPromocionesService.calcular(canasta(1, 10), precios("1.00"), reglas, HOY);

        assertEquals("PROMOCION:1", c.getReglaAplicada()); // 10 % de 10 = 1.00 > 50 % de 1 = 0.50
    }
}
