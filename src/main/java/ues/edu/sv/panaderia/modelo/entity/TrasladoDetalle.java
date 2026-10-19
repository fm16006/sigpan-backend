package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Linea de un traslado: una materia prima o un producto, con su cantidad y el costo con que viajo. */
@Entity
@Table(name = "traslado_detalle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrasladoDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "traslado_id", nullable = false)
    private Traslado traslado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "materia_prima_id")
    private MateriaPrima materiaPrima;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal cantidad;

    /** Costo promedio de la sucursal de origen al momento del traslado; es el costo de entrada en el destino. */
    @Column(name = "costo_unitario", nullable = false, precision = 12, scale = 4)
    @Builder.Default
    private BigDecimal costoUnitario = BigDecimal.ZERO;
}
