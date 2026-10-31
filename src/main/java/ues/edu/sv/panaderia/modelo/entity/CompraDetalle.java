package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "compras_detalle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompraDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "compra_id", nullable = false)
    private Compra compra;

    /** Materia prima comprada. Exactamente uno de materiaPrima o producto está presente. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "materia_prima_id")
    private MateriaPrima materiaPrima;

    /** Producto de reventa comprado. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal cantidad;

    @Column(name = "costo_unitario", nullable = false, precision = 12, scale = 4)
    private BigDecimal costoUnitario;

    /** HU-65: lote y vencimiento de lo comprado. */
    @Column(length = 40)
    private String lote;

    @Column(name = "fecha_vencimiento")
    private java.time.LocalDate fechaVencimiento;

    /** HU-66: unidad de la factura; cantidad y costo de arriba quedan en la unidad base. */
    @Column(length = 30)
    private String unidad;

    @Column(name = "cantidad_unidad", precision = 10, scale = 3)
    private BigDecimal cantidadUnidad;

    @Column(name = "costo_unidad", precision = 12, scale = 4)
    private BigDecimal costoUnidad;

    public BigDecimal subtotal() {
        return cantidad.multiply(costoUnitario);
    }
}
