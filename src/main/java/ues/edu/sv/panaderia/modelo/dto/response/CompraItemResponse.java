package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ues.edu.sv.panaderia.config.TipoDocumentoCompra;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Una compra vista desde un insumo o producto: la línea comprada con su proveedor y documento. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompraItemResponse {

    private Integer compraId;

    private LocalDate fecha;

    private Integer proveedorId;

    private String proveedor;

    private TipoDocumentoCompra tipoDocumento;

    private String numeroDocumento;

    private BigDecimal cantidad;

    private BigDecimal costoUnitario;

    private BigDecimal subtotal;
}
