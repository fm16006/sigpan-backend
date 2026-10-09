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
public class ComboDetalleResponse {

    private Integer id;

    private Integer comboId;

    private String combo;

    private Integer productoId;

    private String producto;

    private Integer cantidad;
}

