package ues.edu.sv.panaderia.modelo.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import ues.edu.sv.panaderia.excepcion.ValidacionCamposException;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LineaVentaRequest {

    /** Tope de unidades por linea y por producto en una misma canasta (evita desbordes y totales absurdos). */
    public static final int CANTIDAD_MAXIMA = 9_999;

    @NotNull(message = "El producto es obligatorio.")
    private Integer productoId;

    @NotNull(message = "La cantidad es obligatoria.")
    @Min(value = 1, message = "La cantidad debe ser mayor que cero.")
    @Max(value = CANTIDAD_MAXIMA, message = "La cantidad no puede pasar de {value} unidades.")
    private Integer cantidad;

    /**
     * Suma las cantidades de un mismo producto en la canasta. Si pasan del tope responde 422 (como la validacion
     * de beans) en vez de desbordar el entero, que daba totales negativos.
     */
    public static int sumar(int a, int b) {

        long suma = (long) a + b;
        if (suma > CANTIDAD_MAXIMA) {
            throw new ValidacionCamposException(Map.of("cantidad",
                    "La cantidad de un mismo producto no puede pasar de " + CANTIDAD_MAXIMA + " unidades."));
        }
        return (int) suma;
    }
}
