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
public class ComboDetalleRequest {

    private Integer comboId;

    private Integer productoId;

    private Integer cantidad;
}

