package ues.edu.sv.panaderia.service;

import ues.edu.sv.panaderia.modelo.dto.response.SugerenciaResponse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** HU-33: sugerencias de la canasta. Desaparecen solas cuando dejan de aplicar porque se recalculan en cada cotizacion. */
final class SugerenciasCanasta {

    /** Se avisa si faltan a lo sumo estas unidades o el 30 % del tramo. */
    static final int CERCA_UNIDADES = 3;

    private SugerenciasCanasta() {
    }

    static List<SugerenciaResponse> calcular(Map<Integer, Integer> canasta, MotorPromocionesService.Reglas reglas,
                                             Function<Integer, String> nombreProducto,
                                             Function<Integer, String> nombreCombo) {

        List<SugerenciaResponse> sugerencias = new ArrayList<>();

        canasta.forEach((productoId, cantidad) -> reglas.escalas().stream()
                .filter(e -> e.productoId().equals(productoId) && e.cantidadMinima() > cantidad)
                .min(Comparator.comparing(MotorPromocionesService.ReglaEscala::cantidadMinima))
                .ifPresent(e -> {
                    int faltan = e.cantidadMinima() - cantidad;
                    if (faltan <= Math.max(CERCA_UNIDADES, Math.ceil(e.cantidadMinima() * 0.3))) {
                        String producto = nombreProducto.apply(productoId);
                        sugerencias.add(new SugerenciaResponse("ESCALA", "ESCALA:" + e.id(), productoId, producto,
                                faltan, e.precioUnitario(), "Agregá " + faltan + " más de " + producto
                                + " y pagás $" + e.precioUnitario().toPlainString() + " c/u."));
                    }
                }));

        for (MotorPromocionesService.ReglaCombo combo : reglas.combos()) {
            Map<Integer, Integer> requeridos = combo.cantidadPorProducto();
            if (requeridos.keySet().stream().noneMatch(canasta::containsKey)) {
                continue;
            }
            List<Map.Entry<Integer, Integer>> incompletos = requeridos.entrySet().stream()
                    .filter(r -> canasta.getOrDefault(r.getKey(), 0) < r.getValue())
                    .toList();
            if (incompletos.size() != 1) {
                continue;
            }
            Map.Entry<Integer, Integer> falta = incompletos.get(0);
            int faltan = falta.getValue() - canasta.getOrDefault(falta.getKey(), 0);
            String producto = nombreProducto.apply(falta.getKey());
            String nombre = nombreCombo.apply(combo.id());
            sugerencias.add(new SugerenciaResponse("COMBO", "COMBO:" + combo.id(), falta.getKey(), producto, faltan,
                    combo.precio(), "Agregá " + faltan + " " + producto + " y completás el combo "
                    + nombre + " ($" + combo.precio().toPlainString() + ")."));
        }

        sugerencias.sort(Comparator.comparingInt(SugerenciaResponse::faltan));
        return sugerencias;
    }
}
