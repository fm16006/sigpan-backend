package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ues.edu.sv.panaderia.config.Especialidad;
import ues.edu.sv.panaderia.config.TipoProducto;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductoRequest {

    @NotBlank(message = "El codigo es obligatorio")
    @Size(max = 30, message = "El codigo no puede tener mas de 30 caracteres")
    private String codigo;

    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    private String descripcion;

    @NotNull(message = "El precio es obligatorio")
    @Positive(message = "El precio debe ser mayor que cero")
    private BigDecimal precio;

    @NotNull(message = "La categoria es obligatoria")
    private Integer categoriaId;

    @PositiveOrZero(message = "El stock minimo no puede ser negativo")
    private Integer stockMinimo;

    @NotBlank(message = "La unidad de venta es obligatoria")
    @Size(max = 30, message = "La unidad de venta no puede tener mas de 30 caracteres")
    private String unidadVenta;

    @Size(max = 255, message = "Los alergenos no pueden tener mas de 255 caracteres")
    private String alergenos;

    @NotNull(message = "La especialidad es obligatoria")
    private Especialidad especialidad;

    /** Opcional: al crear se asume ELABORADO; al actualizar, si falta se conserva el tipo actual. */
    private TipoProducto tipo;

    /** Opcional: al crear se asume true; al actualizar, si falta se conserva el valor actual. */
    private Boolean disponiblePos;

    /** Opcional: al crear se asume true; al actualizar, si falta se conserva el valor actual. */
    private Boolean disponibleTienda;

    /** Opcional: al crear se asume false; al actualizar, si falta se conserva el valor actual. */
    private Boolean exentoIva;

    /** HU-55: anticipacion minima en horas; vacio si no es por encargo. */
    @jakarta.validation.constraints.Positive(message = "La anticipación debe ser mayor que cero")
    @jakarta.validation.constraints.Max(value = 720, message = "La anticipación no puede pasar de 720 horas")
    private Integer anticipacionHoras;
}
