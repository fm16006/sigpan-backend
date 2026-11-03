package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TurnoCajaResponse {

    private Integer id;

    private Integer cajaId;

    private String caja;

    private Integer usuarioId;

    private String usuario;

    private String estado;

    private LocalDateTime apertura;

    private BigDecimal fondoInicial;

    private LocalDateTime cierre;

    private Integer cantidadVentas;

    private BigDecimal totalVentas;

    /** Efectivo neto de las ventas (recibido menos cambio). */
    private BigDecimal efectivoVentas;

    private BigDecimal tarjetaVentas;

    /** Fondo inicial mas efectivo de las ventas. */
    private BigDecimal efectivoEsperado;

    private BigDecimal efectivoContado;

    /** Contado menos esperado: negativo es faltante. */
    private BigDecimal diferencia;

    private String observacion;

    /** Quien cerro el turno; nulo si sigue abierto o si se cerro antes de HU-68. */
    private Integer cerradoPorId;

    private String cerradoPor;

    /** HU-68: cambios de cajero del turno, del mas antiguo al mas reciente. */
    @Builder.Default
    private List<CambioCajeroResponse> cambios = List.of();
}
