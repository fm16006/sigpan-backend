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
     * Solo para /ventas/mostrador: caja donde se cobra. Debe pertenecer a la sucursal del cajero;
     * si no viene se usa la primera caja activa de su sucursal.
     */
    private Integer cajaId;

    /**
     * Total a pagar que el cliente vio al cotizar. Opcional: si viene y ya no coincide con lo que el servidor
     * calcula al confirmar (cambio la configuracion del IVA, un precio o una promocion), se responde 409
     * con el codigo TOTAL_CAMBIO para que el cliente vuelva a cotizar.
     */
    private java.math.BigDecimal totalEsperado;

    public RegistroVentaRequest(List<LineaVentaRequest> lineas) {
        this.lineas = lineas;
    }
}
