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

    /** HU-36: 01 consumidor final (por defecto) o 03 credito fiscal. */
    private String tipoDte;

    @jakarta.validation.constraints.Size(max = 250, message = "El nombre del receptor admite hasta 250 caracteres.")
    private String receptorNombre;

    /** 36 NIT o 13 DUI. */
    private String receptorTipoDocumento;

    @jakarta.validation.constraints.Size(max = 20, message = "El documento admite hasta 20 caracteres.")
    private String receptorNumDocumento;

    @jakarta.validation.constraints.Size(max = 10, message = "El NRC admite hasta 10 caracteres.")
    private String receptorNrc;

    @jakarta.validation.constraints.Size(max = 100, message = "El correo admite hasta 100 caracteres.")
    private String receptorCorreo;

    public RegistroVentaRequest(List<LineaVentaRequest> lineas) {
        this.lineas = lineas;
    }
}
