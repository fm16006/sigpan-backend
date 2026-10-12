package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProduccionRequest {

    private Integer productoId;

    private Integer formulaId;

    private Integer cantidad;

    private String comentario;
}
