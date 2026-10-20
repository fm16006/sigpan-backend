package ues.edu.sv.panaderia.excepcion;

import java.util.Map;

/** Parametros de un reporte que no pasan la validacion: HTTP 400 con un mensaje por campo. */
public class ParametrosInvalidosException extends SolicitudInvalidaException {

    private final Map<String, String> errores;

    public ParametrosInvalidosException(Map<String, String> errores) {
        super("Revisá los parámetros del reporte.");
        this.errores = Map.copyOf(errores);
    }

    public Map<String, String> getErrores() {
        return errores;
    }
}
