package ues.edu.sv.panaderia.modelo.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Cambio manual de los canales de venta de un producto; al menos un canal. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CanalesProductoRequest {

    @Schema(description = "Habilita o deshabilita el producto en el punto de venta; omitido = sin cambio")
    private Boolean disponiblePos;

    @Schema(description = "Habilita o deshabilita el producto en la tienda en linea; omitido = sin cambio")
    private Boolean disponibleTienda;

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "Indica al menos un canal: disponiblePos o disponibleTienda")
    public boolean isAlMenosUnCanal() {
        return disponiblePos != null || disponibleTienda != null;
    }
}
