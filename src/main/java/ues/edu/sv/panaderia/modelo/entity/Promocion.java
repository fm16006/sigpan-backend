package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;
import ues.edu.sv.panaderia.config.AlcancePromocion;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "promociones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Promocion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(columnDefinition = "TEXT")
    private String descripcion;

    @Column(nullable = false, length = 30)
    private String tipo;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Column(name = "cantidad_minima")
    @Builder.Default
    private Integer cantidadMinima = 1;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin", nullable = false)
    private LocalDate fechaFin;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    /** DD-04: desempate entre candidatas con el mismo total. Mayor valor gana. */
    @Column(nullable = false)
    @Builder.Default
    private Integer prioridad = 0;

    /** HU-64: a que productos alcanza. Se resuelve al cotizar, no se materializa la lista de productos. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AlcancePromocion alcance = AlcancePromocion.PRODUCTOS;
}
