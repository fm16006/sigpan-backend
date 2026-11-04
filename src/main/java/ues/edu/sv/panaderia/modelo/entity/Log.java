
package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Log {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "mensaje", nullable = false, length = 1000)
    private String mensaje;

    /**
     * Valor posterior del dato (JSON). Se mantiene el nombre de la columna valor
     * por compatibilidad; desde HU-04 representa el estado nuevo. Sin tope desde V42 (DEF-22).
     */
    @Column(name = "valor", columnDefinition = "TEXT")
    private String valor;

    /** Valor anterior del dato (JSON). Null cuando la operacion no modifica un valor existente. */
    @Column(name = "valor_anterior", columnDefinition = "TEXT")
    private String valorAnterior;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;


    @PrePersist
    protected void onCreate() {
        if (fecha == null) {
            fecha = LocalDateTime.now();
        }
    }
}
