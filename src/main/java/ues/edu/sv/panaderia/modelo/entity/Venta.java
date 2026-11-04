package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ventas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Sucursal sucursal;

    /** Solo las ventas de mostrador pasan por una caja. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "caja_id")
    private Caja caja;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "turno_id")
    private TurnoCaja turno;

    @OneToMany(
            mappedBy = "venta",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @Builder.Default
    private List<PedidoEstado> estados = new ArrayList<>();

    @Column(nullable = false, length = 20)
    private String tipo;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String estado = "PENDIENTE";

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal descuento = BigDecimal.ZERO;

    /** Total a pagar. Ya incluye el IVA, vaya o no incluido en los precios. */
    @Column(nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal total = BigDecimal.ZERO;

    /** Configuracion del IVA con la que se calculo esta venta; no cambia aunque la empresa la modifique. */
    @Column(name = "aplica_iva", nullable = false)
    @Builder.Default
    private Boolean aplicaIva = true;

    @Column(name = "iva_incluido", nullable = false)
    @Builder.Default
    private Boolean ivaIncluido = true;

    @Column(name = "tasa_iva_aplicada", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal tasaIvaAplicada = new BigDecimal("13.00");

    /** Ventas gravadas sin IVA. */
    @Column(name = "ventas_gravadas", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal ventasGravadas = BigDecimal.ZERO;

    /** Ventas exentas o no sujetas. */
    @Column(name = "ventas_exentas", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal ventasExentas = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal iva = BigDecimal.ZERO;

    @Column(name = "metodo_pago", length = 20)
    private String metodoPago;

    @Column(name = "efectivo_recibido", precision = 10, scale = 2)
    private BigDecimal efectivoRecibido;

    @Column(name = "monto_tarjeta", precision = 10, scale = 2)
    private BigDecimal montoTarjeta;

    @Column(precision = 10, scale = 2)
    private BigDecimal cambio;

    /** RETIRO o ENTREGA; solo pedidos en linea. */
    @Column(length = 10)
    private String modalidad;

    @Column(name = "fecha_programada")
    private LocalDateTime fechaProgramada;

    @Column(name = "direccion_entrega", length = 255)
    private String direccionEntrega;

    @Column(name = "telefono_contacto", length = 30)
    private String telefonoContacto;

    /** HU-55: pedido con productos por encargo (produccion especial). */
    @Column(nullable = false)
    @Builder.Default
    private Boolean encargo = false;

    /** HU-37: anulacion con motivo, quien la hizo y quien la autorizo. */
    @Column(name = "motivo_anulacion", length = 255)
    private String motivoAnulacion;

    @Column(name = "fecha_anulacion")
    private LocalDateTime fechaAnulacion;

    @Column(name = "anulada_por")
    private Integer anuladaPor;

    @Column(name = "autorizada_por")
    private Integer autorizadaPor;

    /** HU-36: campos DTE. 01 consumidor final, 03 credito fiscal. */
    @Column(name = "tipo_dte", length = 2)
    private String tipoDte;

    @Column(name = "numero_control", length = 31, updatable = false)
    private String numeroControl;

    @Column(name = "codigo_generacion", length = 36, updatable = false)
    private String codigoGeneracion;

    /** 1 contado, 2 credito, 3 otro. */
    @Column(name = "condicion_operacion")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.SMALLINT)
    private Integer condicionOperacion;

    @Column(name = "receptor_nombre", length = 250)
    private String receptorNombre;

    /** 36 NIT, 13 DUI. */
    @Column(name = "receptor_tipo_documento", length = 2)
    private String receptorTipoDocumento;

    @Column(name = "receptor_num_documento", length = 20)
    private String receptorNumDocumento;

    @Column(name = "receptor_nrc", length = 10)
    private String receptorNrc;

    @Column(name = "receptor_correo", length = 100)
    private String receptorCorreo;

    /** HU-36 (V43): version del esquema (1 factura, 3 credito fiscal), ambiente 00 pruebas, modelo 1 previo. */
    @Column(name = "version_dte", updatable = false)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.SMALLINT)
    private Integer versionDte;

    @Column(length = 2, updatable = false)
    private String ambiente;

    @Column(name = "tipo_modelo", updatable = false)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.SMALLINT)
    private Integer tipoModelo;

    /** 1 normal, 2 contingencia. */
    @Column(name = "tipo_operacion", updatable = false)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.SMALLINT)
    private Integer tipoOperacion;

    /** Actividad economica del receptor (CAT-019). */
    @Column(name = "receptor_cod_actividad", length = 6)
    private String receptorCodActividad;

    @Column(name = "receptor_desc_actividad", length = 150)
    private String receptorDescActividad;

    @Column(name = "receptor_nombre_comercial", length = 150)
    private String receptorNombreComercial;

    /** Departamento (CAT-012) y municipio (CAT-013) del receptor; la direccion es el complemento. */
    @Column(name = "receptor_departamento", length = 2)
    private String receptorDepartamento;

    @Column(name = "receptor_municipio", length = 2)
    private String receptorMunicipio;

    @Column(name = "receptor_direccion", length = 200)
    private String receptorDireccion;

    @Column(name = "receptor_telefono", length = 30)
    private String receptorTelefono;

    /** "DOCE 50/100 DÓLARES"; se calcula en el servidor con el total. */
    @Column(name = "total_letras", length = 200)
    private String totalLetras;

    /** Sello que devolveria Hacienda al recibir el DTE. Nulo: no se transmite. */
    @Column(name = "sello_recepcion", length = 40)
    private String selloRecepcion;
}