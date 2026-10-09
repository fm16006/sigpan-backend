package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.ComboRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboResponse;
import ues.edu.sv.panaderia.modelo.entity.Combo;

@Component
public class ComboMapper {

    public Combo toEntity(ComboRequest request) {

        return Combo.builder()
                .nombre(request.getNombre())
                .descripcion(request.getDescripcion())
                .precio(request.getPrecio())
                .activo(true)
                .build();
    }

    public void updateEntity(
            Combo combo,
            ComboRequest request
    ) {

        combo.setNombre(request.getNombre());
        combo.setDescripcion(request.getDescripcion());
        combo.setPrecio(request.getPrecio());
    }

    public ComboResponse toResponse(Combo combo) {

        return ComboResponse.builder()
                .id(combo.getId())
                .nombre(combo.getNombre())
                .descripcion(combo.getDescripcion())
                .precio(combo.getPrecio())
                .activo(combo.getActivo())
                .build();
    }
}

