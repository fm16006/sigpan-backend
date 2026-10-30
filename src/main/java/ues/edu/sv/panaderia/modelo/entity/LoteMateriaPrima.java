package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** HU-65: lote de un insumo con su vencimiento y lo que queda de el. */
@Entity
@Table(name = "lotes_materia_prima")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoteMateriaPrima {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "materia_prima_id", nullable = false)
    private MateriaPrima materiaPrima;

    @Column(name = "compra_detalle_id")
    private Integer compraDetalleId;

    @Column(length = 40)
    private String numero;

    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

    @Column(name = "fecha_ingreso", nullable = false)
    @Builder.Default
    private LocalDateTime fechaIngreso = LocalDateTime.now();

    @Column(name = "cantidad_inicial", nullable = false, precision = 10, scale = 3)
    private BigDecimal cantidadInicial;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal cantidad;

    public String etiqueta() {
        String nombre = numero == null ? "sin lote" : "lote " + numero;
        return fechaVencimiento == null ? nombre : nombre + " (vence " + fechaVencimiento + ")";
    }
}
