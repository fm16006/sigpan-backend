package ues.edu.sv.panaderia.modelo.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromocionProductoRequest {

    private Integer promocionId;

    private Integer productoId;
}

