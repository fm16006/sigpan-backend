package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PedidoEstadoRequest {

    private Integer ventaId;

    private String estado;

    private String comentario;
}
