package ues.edu.sv.panaderia.excepcion;

/** Datos que el cliente puede corregir. Se traduce a HTTP 400. */
public class SolicitudInvalidaException extends RuntimeException {

    public SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}
