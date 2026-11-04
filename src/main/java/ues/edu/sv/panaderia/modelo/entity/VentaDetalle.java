package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "venta_detalle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
/** HU-31: la linea es inmutable una vez registrada (columnas no actualizables y trigger V33). */
public class VentaDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id", nullable = false, updatable = false)
    private Venta venta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false, updatable = false)
    private Producto producto;

    @Column(nullable = false, updatable = false)
    private Integer cantidad;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal descuento = BigDecimal.ZERO;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal subtotal;

    /** La linea era exenta de IVA cuando se vendio. */
    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Boolean exento = false;

    /**
     * Costo unitario vigente del producto al momento de la venta (DD-09), copiado como valor: el costo promedio
     * de la formula o de la compra segun el producto. Nulo solo en lineas anteriores que no se pudieron rellenar.
     */
    // Se completa despues solo en los encargos (HU-55); el trigger de V33 solo deja llenarlo si estaba nulo.
    @Column(name = "costo_unitario", precision = 12, scale = 4)
    private BigDecimal costoUnitario;

    /** Regla del motor que originó el descuento, formato TIPO:ID (PROMOCION:5, COMBO:2, ESCALA:9). */
    @Column(name = "regla_aplicada", updatable = false, length = 60)
    private String reglaAplicada;

    /** HU-36: tipo de item del DTE (CAT-011, 1 bien). Se fija al insertar: el trigger no deja cambiarlo. */
    @Column(name = "tipo_item", updatable = false)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.SMALLINT)
    private Integer tipoItem;

    /** HU-36: unidad de medida del DTE (CAT-014, 59 unidad), segun la unidad de venta del producto. */
    @Column(name = "uni_medida", updatable = false)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.SMALLINT)
    private Integer uniMedida;
}