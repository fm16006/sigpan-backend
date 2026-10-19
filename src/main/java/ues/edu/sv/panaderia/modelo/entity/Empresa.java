package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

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

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    @PrePersist
    @PreUpdate
    protected void alGuardar() {
        actualizadoEn = LocalDateTime.now();
    }
}
