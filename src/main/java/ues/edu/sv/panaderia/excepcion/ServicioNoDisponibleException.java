package ues.edu.sv.panaderia.excepcion;

/** Falta una dependencia externa o su configuracion. HTTP 503, no es culpa del cliente. */
public class ServicioNoDisponibleException extends RuntimeException {

    public ServicioNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}
