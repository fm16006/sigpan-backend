package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** HU-17: foto de la formula en una version. */
@Entity
@Table(name = "formula_versiones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormulaVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "formula_id", nullable = false)
    private Formula formula;

    @Column(nullable = false)
    private Integer version;

    @Column(name = "vigente_desde", nullable = false)
    private LocalDateTime vigenteDesde;

    /** JSON con nombre, rendimiento, merma y detalles. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String contenido;

    @Column(name = "usuario_id")
    private Integer usuarioId;
}
