package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** HU-66: unidad alterna de compra (quintal, caja...) con su factor a la unidad base. */
@Entity
@Table(name = "unidades_materia_prima")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UnidadMateriaPrima {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "materia_prima_id", nullable = false)
    private MateriaPrima materiaPrima;

    @Column(nullable = false, length = 30)
    private String nombre;

    /** Unidades base que trae una unidad alterna. */
    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal factor;
}
