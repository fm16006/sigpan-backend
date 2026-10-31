package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ErrorResponse {

    private String message;

    private String code;

    /** Errores por campo, para que el cliente los muestre junto a cada input. */
    private Map<String, String> errors;

    /** Productos sin existencia suficiente y lo disponible (HU-40). */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<?> faltantes;
}
