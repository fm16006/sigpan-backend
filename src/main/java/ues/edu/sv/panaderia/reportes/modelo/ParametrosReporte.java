package ues.edu.sv.panaderia.reportes.modelo;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

/** Parametros ya validados y tipados (fechas como {@link LocalDate}, enteros como {@link Integer}, etc.). */
public final class ParametrosReporte {

    private final Map<String, Object> valores;

    public ParametrosReporte(Map<String, Object> valores) {
        this.valores = Map.copyOf(valores);
    }

    public Optional<LocalDate> fecha(String clave) {
        return Optional.ofNullable((LocalDate) valores.get(clave));
    }

    public LocalDate fechaObligatoria(String clave) {
        return fecha(clave).orElseThrow(() -> new IllegalStateException("Falta el parametro " + clave));
    }

    public Optional<Integer> entero(String clave) {
        return Optional.ofNullable((Integer) valores.get(clave));
    }

    public Optional<String> texto(String clave) {
        return Optional.ofNullable((String) valores.get(clave));
    }

    public boolean booleano(String clave) {
        return Boolean.TRUE.equals(valores.get(clave));
    }

    public boolean tiene(String clave) {
        return valores.containsKey(clave);
    }

    public Map<String, Object> comoMapa() {
        return valores;
    }
}
