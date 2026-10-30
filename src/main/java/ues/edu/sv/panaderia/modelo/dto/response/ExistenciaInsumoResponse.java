package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** HU-52 y HU-65: existencia del insumo con su vencimiento mas proximo. */
public record ExistenciaInsumoResponse(
        Integer materiaPrimaId,
        String materiaPrima,
        String unidad,
        BigDecimal existencia,
        LocalDate proximoVencimiento,
        List<LoteResponse> lotes
) {
}
