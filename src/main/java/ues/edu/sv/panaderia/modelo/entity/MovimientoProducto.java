package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "movimientos_producto")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoProducto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventario_id", nullable = false)
    private InventarioProducto inventario;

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

    /** Documento de respaldo (compras de reventa). */
    @Column(length = 50)
    private String documento;

    /** HU-21: PRODUCCION o MERMA_PROCESO en lo que mueve una orden; HU-14: MERMA o AJUSTE en lo manual. */
    @Column(length = 20)
    private String clase;

    @Column(nullable = false, precision = 10, scale = 3)
    @Builder.Default
    private BigDecimal costoInicial = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 3)
    @Builder.Default
    private BigDecimal costoFinal = BigDecimal.ZERO;

    @PrePersist
    void completarSucursal() {
        if (sucursal == null && inventario != null) {
            sucursal = inventario.getSucursal();
        }
    }
}
