package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Una línea de compra: una materia prima O un producto de reventa. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompraLineaRequest {

    private Integer materiaPrimaId;

    private Integer productoId;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor que cero")
    @Digits(integer = 7, fraction = 3, message = "La cantidad admite hasta 7 enteros y 3 decimales")
    private BigDecimal cantidad;

    @NotNull(message = "El costo unitario es obligatorio")
    @PositiveOrZero(message = "El costo unitario no puede ser negativo")
    @Digits(integer = 8, fraction = 4, message = "El costo unitario admite hasta 8 enteros y 4 decimales")
    private BigDecimal costoUnitario;

    /** HU-66: unidad alterna en la que viene la factura; sin ella, la unidad base. */
    private Integer unidadId;

    /** HU-65: lote y vencimiento, opcionales. */
    @Size(max = 40, message = "El lote no puede tener mas de 40 caracteres")
    private String lote;

    private java.time.LocalDate fechaVencimiento;
}
