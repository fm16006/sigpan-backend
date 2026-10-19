package ues.edu.sv.panaderia.excepcion;

/** La cuenta esta bloqueada por intentos fallidos de inicio de sesion. HTTP 423. */
public class CuentaBloqueadaException extends RuntimeException {

    public CuentaBloqueadaException(String mensaje) {
        super(mensaje);
    }
}
