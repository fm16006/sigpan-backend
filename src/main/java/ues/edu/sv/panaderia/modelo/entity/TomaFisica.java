package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** HU-54: toma fisica de inventario de insumos. */
@Entity
@Table(name = "tomas_fisicas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TomaFisica {

    public static final String ABIERTA = "ABIERTA";
    public static final String CERRADA = "CERRADA";
    public static final String ANULADA = "ANULADA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(name = "fecha_cierre")
    private LocalDateTime fechaCierre;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String estado = ABIERTA;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(length = 255)
    private String observacion;

    @OneToMany(mappedBy = "toma", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @Builder.Default
    private List<TomaFisicaDetalle> detalles = new ArrayList<>();
}
