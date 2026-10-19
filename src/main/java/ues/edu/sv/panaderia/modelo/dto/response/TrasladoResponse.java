package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrasladoResponse {

    private Integer id;

    /** TRA-000123: el mismo documento aparece en los movimientos de ambas sucursales. */
    private String documento;

    private Integer sucursalOrigenId;

    private String sucursalOrigen;

    private Integer sucursalDestinoId;

    private String sucursalDestino;

    private LocalDate fecha;

    private String nota;

    private Integer usuarioId;

    private String usuario;

    private LocalDateTime creado;

    private Integer totalLineas;

    /** Vacío en el listado; completo en el detalle y al registrar. */
    private List<TrasladoLineaResponse> lineas;
}
