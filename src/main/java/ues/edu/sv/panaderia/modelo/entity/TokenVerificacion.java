package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Token de un solo uso para confirmar el correo de un registro.
 *
 * Se guarda el hash y no el token: si alguien llega a leer esta tabla no puede
 * activar cuentas con lo que encuentre, igual que con una contrasena.
 */
@Entity
@Table(name = "tokens_verificacion", indexes = {
        @Index(name = "idx_token_hash", columnList = "token_hash")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TokenVerificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    /** Null mientras no se haya usado. */
    @Column(name = "usado_en")
    private Instant usadoEn;

    public boolean estaVencido() {
        return Instant.now().isAfter(expiraEn);
    }

    public boolean yaSeUso() {
        return usadoEn != null;
    }
}
