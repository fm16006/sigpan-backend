package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaRequest {

    private Integer usuarioId;

    private String tipo;
}

