package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "producciones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Produccion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "formula_id", nullable = false)
    private Formula formula;

    /** Sucursal donde se produce: de ahi salen los insumos y ahi entra el producto terminado. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Sucursal sucursal;

    @Column(nullable = false)
    private Integer cantidad;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String estado = "PENDIENTE";

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(length = 255)
    private String comentario;

    @Column(name = "fecha_planificada", nullable = false)
    private LocalDate fechaPlanificada;

    /** HU-17: version de la formula al confirmarse. */
    @Column(name = "formula_version")
    private Integer formulaVersion;

    /** HU-21: unidades que salieron y diferencia contra lo planificado. */
    @Column(name = "cantidad_obtenida", precision = 10, scale = 3)
    private java.math.BigDecimal cantidadObtenida;

    @Column(name = "merma_proceso", precision = 10, scale = 3)
    private java.math.BigDecimal mermaProceso;

    /** HU-22: faltantes con los que se confirmo de todos modos. */
    @Column(length = 500)
    private String faltantes;

    /** Unidades esperadas: lotes por rendimiento de la formula. */
    public java.math.BigDecimal cantidadPlanificada() {
        return formula == null || formula.getCantidadProduccion() == null || cantidad == null ? null
                : formula.getCantidadProduccion().multiply(java.math.BigDecimal.valueOf(cantidad));
    }

    @OneToMany(
            mappedBy = "produccion",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @Builder.Default
    private List<ProduccionDetalle> detalles = new ArrayList<>();
}
