package ues.edu.sv.panaderia.modelo.dto.response;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProduccionDetalleResponse {

    private Integer id;

    private Integer produccionId;

    private Integer materiaPrimaId;

    private String materiaPrima;

    private BigDecimal cantidad;
}
