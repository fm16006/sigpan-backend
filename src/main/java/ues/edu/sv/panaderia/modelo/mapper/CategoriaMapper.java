        package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.CategoriaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CategoriaResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;

@Component
public class CategoriaMapper {

    public Categoria toEntity(CategoriaRequest request) {

        return Categoria.builder()
                .nombre(request.getNombre())
                .build();
    }

    public void updateEntity(
            Categoria categoria,
            CategoriaRequest request
    ) {

        categoria.setNombre(request.getNombre());
    }

    public CategoriaResponse toResponse(Categoria categoria) {

        return CategoriaResponse.builder()
                .id(categoria.getId())
                .nombre(categoria.getNombre())
                .build();
    }
}

