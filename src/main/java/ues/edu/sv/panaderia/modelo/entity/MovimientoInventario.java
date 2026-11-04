package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;
import ues.edu.sv.panaderia.config.UsuarioActual;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "movimientos_inventario")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoInventario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventario_id", nullable = false)
    private InventarioMateriaPrima inventario;

    /** Sucursal del inventario movido (copia de inventario.sucursal para filtrar el kardex). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Sucursal sucursal;

    @Column(nullable = false, length = 20)
    private String tipo;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal cantidad;

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(length = 255)
    private String motivo;

    @Column(length = 50)
    private String documento;

    @Column(nullable = false, precision = 10, scale = 3)
    @Builder.Default
    private BigDecimal costoInicial = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 3)
    @Builder.Default
    private BigDecimal costoFinal = BigDecimal.ZERO;

    /** Usuario que hizo el movimiento (el de la sesion); nulo en los anteriores a V28 y en procesos del sistema. */
    @Column(name = "usuario_id")
    private Integer usuarioId;

    /** HU-14: MERMA, AJUSTE o TOMA_FISICA; PRODUCCION en lo que descarga una orden; nulo en compras. */
    @Column(length = 20)
    private String clase;

    /** HU-67: lotes de donde salio o al que entro. */
    @Column(length = 255)
    private String lotes;

    @PrePersist
    void completarSucursal() {
        if (sucursal == null && inventario != null) {
            sucursal = inventario.getSucursal();
        }
        if (usuarioId == null) {
            usuarioId = UsuarioActual.id().orElse(null);
        }
    }
}
