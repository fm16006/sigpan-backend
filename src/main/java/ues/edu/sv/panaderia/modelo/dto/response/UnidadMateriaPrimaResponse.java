package ues.edu.sv.panaderia.modelo.dto.response;

import java.math.BigDecimal;

public record UnidadMateriaPrimaResponse(Integer id, Integer materiaPrimaId, String nombre, BigDecimal factor,
                                         String unidadBase) {
}
