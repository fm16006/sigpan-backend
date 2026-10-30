package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.TipoProducto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Entity
@Table(name = "productos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(columnDefinition = "TEXT")
    private String descripcion;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;


    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    /** Interruptor manual: el producto se ofrece en el punto de venta. Independiente de `activo`. */
    @Column(name = "disponible_pos", nullable = false)
    @Builder.Default
    private Boolean disponiblePos = true;

    /** Interruptor manual: el producto se ofrece en la tienda en linea. Independiente de `activo`. */
    @Column(name = "disponible_tienda", nullable = false)
    @Builder.Default
    private Boolean disponibleTienda = true;

    /** Producto exento de IVA: nunca se grava, aunque la empresa aplique IVA. */
    @Column(name = "exento_iva", nullable = false)
    @Builder.Default
    private Boolean exentoIva = false;

    /** HU-55: horas minimas de anticipacion; nulo si no es por encargo. */
    @Column(name = "anticipacion_horas")
    private Integer anticipacionHoras;

    public boolean porEncargo() {
        return anticipacionHoras != null && anticipacionHoras > 0;
    }

    @Column(name = "imagen_url", length = 500)
    private String imagenUrl;

    /** Ruta del blob en Azure. Necesaria para poder borrarlo o reemplazarlo. */
    @Column(name = "imagen_blob", length = 300)
    private String imagenBlob;

    @OneToMany(mappedBy = "producto", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Formula> formulas = new ArrayList<>();

    /** Existencias de este producto, una por sucursal. */
    @OneToMany(mappedBy = "producto", fetch = FetchType.LAZY)
    @Builder.Default
    private List<InventarioProducto> inventarios = new ArrayList<>();

    /**
     * Inventario de la sucursal mas antigua (la principal). Solo para codigo anterior a HU-61;
     * el codigo nuevo debe pedir el inventario de una sucursal concreta a InventarioSucursalService.
     */
    @Deprecated
    public InventarioProducto getInventario() {
        return inventarios.stream()
                .filter(i -> i.getSucursal() != null)
                .min(Comparator.comparing(i -> i.getSucursal().getId()))
                .orElse(null);
    }

    @Column(name = "stock_minimo", nullable = false)
    private Integer stockMinimo;

    @Column(name = "unidad_venta", nullable = false, length = 30)
    private String unidadVenta;

    @Column(length = 255)
    private String alergenos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Especialidad especialidad;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TipoProducto tipo = TipoProducto.ELABORADO;

    public boolean esReventa() {
        return tipo == TipoProducto.REVENTA;
    }
}
