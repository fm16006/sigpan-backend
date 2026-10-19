package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ues.edu.sv.panaderia.config.TipoDocumentoCompra;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompraRequest {

    @NotNull(message = "El proveedor es obligatorio")
    private Integer proveedorId;

    /** Sucursal que recibe la compra; si se omite, la del usuario que la registra (o la principal). */
    private Integer sucursalId;

    @NotNull(message = "El tipo de documento es obligatorio (FACTURA o CCF)")
    private TipoDocumentoCompra tipoDocumento;

    @NotBlank(message = "El número de documento es obligatorio")
    @Size(max = 30, message = "El número de documento no puede tener más de 30 caracteres")
    private String numeroDocumento;

    @NotNull(message = "La fecha es obligatoria")
    private LocalDate fecha;

    @NotEmpty(message = "La compra debe tener al menos una línea")
    @Valid
    private List<CompraLineaRequest> lineas;
}
