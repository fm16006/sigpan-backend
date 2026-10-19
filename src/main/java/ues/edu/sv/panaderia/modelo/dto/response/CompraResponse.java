package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ues.edu.sv.panaderia.config.TipoDocumentoCompra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompraResponse {

    private Integer id;

    private Integer proveedorId;

    private String proveedor;

    private Integer sucursalId;

    private String sucursal;

    private TipoDocumentoCompra tipoDocumento;

    private String numeroDocumento;

    private LocalDate fecha;

    private BigDecimal total;

    private LocalDateTime creadaEn;

    private Integer totalLineas;

    /** Vacío en el listado; completo en el detalle y al registrar. */
    private List<CompraLineaResponse> lineas;
}
