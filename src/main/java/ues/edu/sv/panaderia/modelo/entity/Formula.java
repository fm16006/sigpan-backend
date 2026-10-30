package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "formulas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Formula {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(nullable = false, length = 150)
    private String descripcion;

    @Column(name = "cantidad_producida", nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidadProduccion;

    /** HU-17: version vigente. */
    @Column(nullable = false)
    @Builder.Default
    private Integer version = 1;

    /** Merma esperada de proceso (DD-06), en porcentaje entre 0 y 100. */
    @Column(name = "porcentaje_merma", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal porcentajeMerma = BigDecimal.ZERO;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    @OneToMany(
            mappedBy = "formula",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @Builder.Default
    private List<FormulaDetalle> detalles = new ArrayList<>();
}