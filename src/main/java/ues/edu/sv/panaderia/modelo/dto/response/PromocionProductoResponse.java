package ues.edu.sv.panaderia.modelo.dto.response;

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
public class PromocionProductoResponse {

    private Integer id;

    private Integer promocionId;

    private String promocion;

    private Integer productoId;

    private String producto;

    private Boolean activo;
}

