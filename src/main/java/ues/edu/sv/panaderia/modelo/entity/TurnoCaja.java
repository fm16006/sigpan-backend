package ues.edu.sv.panaderia.modelo.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "turnos_caja")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TurnoCaja {

    public static final String ABIERTO = "ABIERTO";
    public static final String CERRADO = "CERRADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "caja_id", nullable = false)
    private Caja caja;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String estado = ABIERTO;

    @Column(nullable = false)
    private LocalDateTime apertura;

    @Column(name = "fondo_inicial", nullable = false, precision = 10, scale = 2)
    private BigDecimal fondoInicial;

    private LocalDateTime cierre;

    @Column(name = "efectivo_esperado", precision = 10, scale = 2)
    private BigDecimal efectivoEsperado;

    @Column(name = "efectivo_contado", precision = 10, scale = 2)
    private BigDecimal efectivoContado;

    @Column(precision = 10, scale = 2)
    private BigDecimal diferencia;

    @Column(length = 255)
    private String observacion;

    /** HU-68 / DEF-17: totales congelados al cerrar; nulos mientras el turno sigue abierto. */
    @Column(name = "cantidad_ventas")
    private Integer cantidadVentas;

    @Column(name = "total_ventas", precision = 10, scale = 2)
    private BigDecimal totalVentas;

    @Column(name = "efectivo_ventas", precision = 10, scale = 2)
    private BigDecimal efectivoVentas;

    @Column(name = "tarjeta_ventas", precision = 10, scale = 2)
    private BigDecimal tarjetaVentas;

    /** HU-68: quien cerro el turno; distinto del cajero cuando lo cerro el administrador. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerrado_por")
    private Usuario cerradoPor;
}
