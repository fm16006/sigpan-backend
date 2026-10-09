package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProduccionDetalleRequest {

    private Integer produccionId;

    private Integer materiaPrimaId;

    private BigDecimal cantidad;
}