package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CostoUnitarioResponse {

    private Integer formulaId;

    private Integer productoId;

    private String producto;

    private BigDecimal cantidadProduccion;

    private BigDecimal costoTotal;

    private BigDecimal costoUnitario;

    private List<InsumoCosto> insumos;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class InsumoCosto {

        private Integer materiaPrimaId;

        private String nombre;

        private String unidadMedida;

        private BigDecimal cantidad;

        private BigDecimal costoPromedio;

        private BigDecimal subtotal;
    }
}
