package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegistroVentaRequest {

    @NotEmpty(message = "La venta debe tener al menos un producto.")
    @Valid
    private List<LineaVentaRequest> lineas;

    /**
     * Solo para /ventas/mostrador: caja donde se cobra; si no viene se usa la primera caja activa.
     */
    private Integer cajaId;

    /**
     * Total a pagar que el cliente vio al cotizar. Opcional: si viene y ya no coincide con lo que el servidor
     * calcula al confirmar (cambio la configuracion del IVA, un precio o una promocion), se responde 409
     * con el codigo TOTAL_CAMBIO para que el cliente vuelva a cotizar.
     */
    private java.math.BigDecimal totalEsperado;

    /** EFECTIVO, TARJETA o MIXTO (el pedido en linea: EFECTIVO o TARJETA al recibir). */
    private String metodoPago;

    private java.math.BigDecimal efectivoRecibido;

    /** Solo en el pago mixto. */
    private java.math.BigDecimal montoTarjeta;

    /** Pedido en linea: RETIRO (por defecto) o ENTREGA. */
    private String modalidad;

    /** Fecha y hora de retiro o entrega; nula es lo antes posible. */
    private java.time.LocalDateTime fechaProgramada;

    @jakarta.validation.constraints.Size(max = 255, message = "La dirección admite hasta 255 caracteres.")
    private String direccionEntrega;

    @jakarta.validation.constraints.Size(max = 30, message = "El teléfono admite hasta 30 caracteres.")
    private String telefonoContacto;

    public RegistroVentaRequest(List<LineaVentaRequest> lineas) {
        this.lineas = lineas;
    }
}
