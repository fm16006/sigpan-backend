package ues.edu.sv.panaderia.reportes.especificos;

import java.util.LinkedHashMap;
import java.util.Map;

/** Utilidades comunes de los reportes especificos. */
final class Filas {

    private Filas() {
    }

    /**
     * La fila de totales sin las celdas vacias: {@code DatosReporte} la copia con {@code Map.copyOf}, que no admite
     * valores nulos. Una clave ausente se muestra igual que un valor nulo (celda vacia).
     */
    static Map<String, Object> sinNulos(Map<String, Object> fila) {
        Map<String, Object> limpia = new LinkedHashMap<>();
        fila.forEach((clave, valor) -> {
            if (valor != null) {
                limpia.put(clave, valor);
            }
        });
        return limpia;
    }
}
