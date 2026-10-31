package ues.edu.sv.panaderia.excepcion;

import java.math.BigDecimal;
import java.util.List;

/** HU-22: HTTP 409, codigo INSUMOS_INSUFICIENTES, con cuanto falta de cada insumo. */
public class InsumosInsuficientesException extends ConflictoException {

    public record Faltante(Integer materiaPrimaId, String materiaPrima, String unidad,
                           BigDecimal requerido, BigDecimal disponible, BigDecimal falta) {
    }

    private final List<Faltante> faltantes;

    public InsumosInsuficientesException(String mensaje, List<Faltante> faltantes) {
        super(mensaje);
        this.faltantes = List.copyOf(faltantes);
    }

    public List<Faltante> getFaltantes() {
        return faltantes;
    }
}
