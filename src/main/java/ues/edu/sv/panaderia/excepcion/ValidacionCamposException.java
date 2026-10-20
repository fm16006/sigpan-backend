package ues.edu.sv.panaderia.excepcion;

import java.util.Map;

/** Datos que el cliente puede corregir, con un mensaje por campo. Se traduce a HTTP 422 como la validacion de beans. */
public class ValidacionCamposException extends RuntimeException {

    private final Map<String, String> errores;

    public ValidacionCamposException(Map<String, String> errores) {
        super("Revisa los datos ingresados.");
        this.errores = Map.copyOf(errores);
    }

    public Map<String, String> getErrores() {
        return errores;
    }
}
