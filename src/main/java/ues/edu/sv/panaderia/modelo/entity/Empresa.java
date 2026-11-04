package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Datos legales y de contacto de la empresa. Tabla de una sola fila (id = 1). */
@Entity
@Table(name = "empresa")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Empresa {

    public static final int ID_UNICO = 1;

    @Id
    private Integer id;

    @Column(name = "razon_social", nullable = false, length = 120)
    private String razonSocial;

    @Column(name = "nombre_comercial", nullable = false, length = 100)
    private String nombreComercial;

    @Column(nullable = false, length = 17)
    private String nit;

    @Column(nullable = false, length = 9)
    private String nrc;

    @Column(nullable = false, length = 150)
    private String giro;

    @Column(nullable = false, length = 200)
    private String direccion;

    @Column(nullable = false, length = 20)
    private String telefono;

    @Column(length = 100)
    private String correo;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    /** Ruta del blob en Azure. Necesaria para poder borrarlo o reemplazarlo. */
    @Column(name = "logo_blob", length = 300)
    private String logoBlob;

    /** Si la empresa cobra IVA. Si no, todo se vende como no sujeto/exento. */
    @Column(name = "aplica_iva", nullable = false)
    @Builder.Default
    private Boolean aplicaIva = true;

    /** Si el precio de los productos ya trae el IVA (true) o el IVA se suma al precio (false). */
    @Column(name = "iva_incluido", nullable = false)
    @Builder.Default
    private Boolean ivaIncluido = true;

    /** Tasa de IVA en porcentaje (13.00 = 13 %). */
    @Column(name = "tasa_iva", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal tasaIva = new BigDecimal("13.00");

    /** HU-36: datos del emisor en el DTE. Actividad economica (CAT-019); su descripcion es el giro. */
    @Column(name = "cod_actividad", length = 6)
    private String codActividad;

    /** Departamento (CAT-012) y municipio (CAT-013); la direccion es el complemento. */
    @Column(length = 2)
    private String departamento;

    @Column(length = 2)
    private String municipio;

    /** CAT-009: 01 sucursal, 02 casa matriz, 04 bodega, 07 predio, 20 otro. */
    @Column(name = "tipo_establecimiento", length = 2)
    private String tipoEstablecimiento;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    @PrePersist
    @PreUpdate
    protected void alGuardar() {
        actualizadoEn = LocalDateTime.now();
    }
}
