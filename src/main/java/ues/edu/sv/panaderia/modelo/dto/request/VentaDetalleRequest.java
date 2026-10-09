package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaDetalleRequest {

    private Integer ventaId;

    private Integer productoId;

    private Integer cantidad;
}

