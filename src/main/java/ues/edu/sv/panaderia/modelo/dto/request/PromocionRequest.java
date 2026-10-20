package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromocionRequest {

    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    private String descripcion;

    @NotBlank(message = "El tipo de descuento es obligatorio")
    @Pattern(regexp = "PORCENTAJE|MONTO", message = "El tipo de descuento debe ser PORCENTAJE o MONTO")
    private String tipoDescuento;

    @NotNull(message = "El valor del descuento es obligatorio")
    @PositiveOrZero(message = "El valor del descuento no puede ser negativo")
    private BigDecimal valorDescuento;

    /** Mes completo de vigencia "YYYY-MM". Si viene, reemplaza fechaInicio y fechaFin. */
    @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "El mes debe tener el formato YYYY-MM")
    private String mes;

    private LocalDate fechaInicio;

    private LocalDate fechaFin;

    /** DD-04: desempate entre promociones con el mismo total. Por defecto 0. */
    @Min(value = 0, message = "La prioridad no puede ser negativa")
    private Integer prioridad;

    /**
     * HU-64: TODOS, CATEGORIAS o PRODUCTOS. Si no viene, la promocion conserva su alcance actual
     * (PRODUCTOS al crearla) y los productos se siguen administrando por /promociones-productos.
     */
    @Pattern(regexp = "TODOS|CATEGORIAS|PRODUCTOS", message = "El alcance debe ser TODOS, CATEGORIAS o PRODUCTOS")
    private String alcance;

    /** Categorias alcanzadas; solo se usan con alcance CATEGORIAS. */
    private List<Integer> categoriaIds;

    /** Productos alcanzados; solo se usan con alcance PRODUCTOS. */
    private List<Integer> productoIds;

    @AssertTrue(message = "Indique un mes o un rango de fechas de inicio y fin")
    @JsonIgnore
    public boolean isVigenciaCompleta() {
        if (tieneMes()) {
            return true;
        }
        return fechaInicio != null && fechaFin != null;
    }

    @AssertTrue(message = "La fecha de fin no puede ser anterior a la de inicio")
    @JsonIgnore
    public boolean isRangoDeFechasValido() {
        if (tieneMes()) {
            return true;
        }
        return fechaInicio == null || fechaFin == null || !fechaFin.isBefore(fechaInicio);
    }

    @AssertTrue(message = "El porcentaje de descuento no puede ser mayor que 100")
    @JsonIgnore
    public boolean isPorcentajeValido() {
        return !"PORCENTAJE".equals(tipoDescuento)
                || valorDescuento == null
                || valorDescuento.compareTo(BigDecimal.valueOf(100)) <= 0;
    }

    @JsonIgnore
    private boolean tieneMes() {
        return mes != null && !mes.isBlank();
    }
}
