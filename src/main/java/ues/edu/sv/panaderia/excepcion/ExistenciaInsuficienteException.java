package ues.edu.sv.panaderia.excepcion;

import java.util.List;

/** HU-40: HTTP 400, codigo EXISTENCIA_INSUFICIENTE, con lo disponible para proponer el ajuste. */
public class ExistenciaInsuficienteException extends SolicitudInvalidaException {

    public record Faltante(Integer productoId, String producto, Integer solicitado, Integer disponible) {
    }

    private final List<Faltante> faltantes;

    public ExistenciaInsuficienteException(String mensaje, List<Faltante> faltantes) {
        super(mensaje);
        this.faltantes = List.copyOf(faltantes);
    }

    public List<Faltante> getFaltantes() {
        return faltantes;
    }
}
