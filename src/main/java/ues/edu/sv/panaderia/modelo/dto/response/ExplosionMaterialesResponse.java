package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/**
 * Explosion de materiales: insumos necesarios para producir una cantidad de unidades,
 * con la merma esperada aplicada y la existencia actual de cada insumo.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExplosionMaterialesResponse {

    private Integer formulaId;

    private Integer productoId;

    private String producto;

    private BigDecimal cantidadAProducir;

    private BigDecimal cantidadProduccion;

    private BigDecimal porcentajeMerma;

    /** Sucursal cuya existencia se uso para comparar los insumos. */
    private Integer sucursalId;

    private List<InsumoExplosion> insumos;

    /** true si todos los insumos alcanzan. */
    private boolean alcanza;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class InsumoExplosion {

        private Integer materiaPrimaId;

        private String nombre;

        private String unidadMedida;

        /** Cantidad de la formula escalada, sin merma. */
        private BigDecimal cantidadFormula;

        /** Cantidad a comprar o reservar: escalada y con merma, redondeada hacia arriba. */
        private BigDecimal cantidadRequerida;

        /** Cantidad actual del inventario del insumo (0 si no tiene inventario). */
        private BigDecimal existencia;

        /** true si la existencia cubre la cantidad requerida. */
        private boolean suficiente;
    }
}
