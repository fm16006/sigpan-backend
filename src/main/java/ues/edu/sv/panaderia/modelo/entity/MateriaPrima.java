package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Entity
@Table(name = "materias_primas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MateriaPrima {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(name = "unidad_medida", nullable = false, length = 20)
    private String unidadMedida;

    @Column(name = "descripcion", nullable = false)
    private String descripcion;

    @Column(name = "stock_minimo", nullable = false, precision = 10, scale = 3)
    @Builder.Default
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    @Column(precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal precio = BigDecimal.ZERO;

    /** HU-13: al llegar a este saldo se avisa para comprar. */
    @Column(name = "punto_reorden", nullable = false, precision = 10, scale = 3)
    @Builder.Default
    private BigDecimal puntoReorden = BigDecimal.ZERO;

    /** Cantidad que se sugiere comprar; nula usa el doble del punto de reorden menos la existencia. */
    @Column(name = "cantidad_reorden", precision = 10, scale = 3)
    private BigDecimal cantidadReorden;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    /** Existencias de esta materia prima, una por sucursal. */
    @OneToMany(mappedBy = "materiaPrima", fetch = FetchType.LAZY)
    @Builder.Default
    private List<InventarioMateriaPrima> inventarios = new ArrayList<>();

    /**
     * Inventario de la sucursal mas antigua (la principal). Solo para codigo anterior a HU-61;
     * el codigo nuevo debe pedir el inventario de una sucursal concreta a InventarioSucursalService.
     */
    @Deprecated
    public InventarioMateriaPrima getInventario() {
        return inventarios.stream()
                .filter(i -> i.getSucursal() != null)
                .min(Comparator.comparing(i -> i.getSucursal().getId()))
                .orElse(null);
    }
}