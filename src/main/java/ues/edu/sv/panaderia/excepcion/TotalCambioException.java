package ues.edu.sv.panaderia.excepcion;

/**
 * El total que el cliente cotizo ya no coincide con el que el servidor calcula al confirmar
 * (cambio la configuracion del IVA, un precio o una promocion). HTTP 409, codigo TOTAL_CAMBIO:
 * el cliente debe volver a cotizar antes de cobrar.
 */
public class TotalCambioException extends ConflictoException {

    public TotalCambioException(String mensaje) {
        super(mensaje);
    }
}
