package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** HU-68: el turno abierto pasa de un cajero a otro sin cerrarse. */
@Entity
@Table(name = "turno_caja_cambios")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TurnoCajaCambio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turno_id", nullable = false)
    private TurnoCaja turno;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_anterior", nullable = false)
    private Usuario anterior;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_nuevo", nullable = false)
    private Usuario nuevo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "realizado_por", nullable = false)
    private Usuario realizadoPor;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(length = 255)
    private String nota;
}
