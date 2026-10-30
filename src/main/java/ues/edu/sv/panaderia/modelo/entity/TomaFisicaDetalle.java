package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "tomas_fisicas_detalle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TomaFisicaDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "toma_id", nullable = false)
    private TomaFisica toma;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "materia_prima_id", nullable = false)
    private MateriaPrima materiaPrima;

    @Column(name = "saldo_sistema", nullable = false, precision = 10, scale = 3)
    private BigDecimal saldoSistema;

    @Column(precision = 10, scale = 3)
    private BigDecimal contado;

    /** Contado menos saldo; nulo mientras no se cuenta. */
    public BigDecimal diferencia() {
        return contado == null ? null : contado.subtract(saldoSistema);
    }
}
