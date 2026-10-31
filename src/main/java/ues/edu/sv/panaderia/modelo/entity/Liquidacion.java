package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalTime;

@Entity
@Table(name = "liquidaciones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Liquidacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    /** Existencia que se espera vender a precio normal. */
    @Column(nullable = false)
    private Integer umbral;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    /** Cierre de la jornada: a esta hora se retira. */
    @Column(name = "hora_fin", nullable = false)
    private LocalTime horaFin;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal porcentaje;

    @Column(nullable = false)
    @Builder.Default
    private Integer prioridad = 0;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;
}
