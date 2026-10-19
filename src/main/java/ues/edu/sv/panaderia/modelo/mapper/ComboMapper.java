package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.ComboRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;
import ues.edu.sv.panaderia.modelo.entity.Combo;

@Component
public class ComboMapper {

    public Combo toEntity(ComboRequest request, Categoria categoria) {

        return Combo.builder()
                .nombre(request.getNombre())
                .descripcion(request.getDescripcion())
                .precio(request.getPrecio())
                .categoria(categoria)
                .activo(true)
                .build();
    }

    public void updateEntity(
            Combo combo,
            ComboRequest request,
            Categoria categoria
    ) {

        combo.setNombre(request.getNombre());
        combo.setDescripcion(request.getDescripcion());
        combo.setPrecio(request.getPrecio());
        combo.setCategoria(categoria);
    }

    public ComboResponse toResponse(Combo combo) {

        return ComboResponse.builder()
                .id(combo.getId())
                .nombre(combo.getNombre())
                .descripcion(combo.getDescripcion())
                .precio(combo.getPrecio())
                .activo(combo.getActivo())
                .categoriaId(combo.getCategoria() == null ? null : combo.getCategoria().getId())
                .categoria(combo.getCategoria() == null ? null : combo.getCategoria().getNombre())
                .build();
    }
}
