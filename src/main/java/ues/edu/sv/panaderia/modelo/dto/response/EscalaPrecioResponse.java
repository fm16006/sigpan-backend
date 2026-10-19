package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscalaPrecioResponse {

    private Integer id;

    private Integer productoId;

    private String producto;

    private Integer cantidadMinima;

    private BigDecimal precioUnitario;

    private Boolean activo;
}
