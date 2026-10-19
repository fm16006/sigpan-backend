package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.CategoriaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CategoriaResponse;
import ues.edu.sv.panaderia.modelo.entity.Categoria;

@Component
public class CategoriaMapper {

    public Categoria toEntity(CategoriaRequest request) {

        return Categoria.builder()
                .nombre(limpiar(request.getNombre()))
                .descripcion(limpiar(request.getDescripcion()))
                .activo(true)
                .build();
    }

    public void updateEntity(
            Categoria categoria,
            CategoriaRequest request
    ) {

        categoria.setNombre(limpiar(request.getNombre()));
        categoria.setDescripcion(limpiar(request.getDescripcion()));
    }

    /** Respuesta sin conteo de uso (los conteos quedan en cero). */
    public CategoriaResponse toResponse(Categoria categoria) {

        return toResponse(categoria, 0, 0, 0, 0);
    }

    public CategoriaResponse toResponse(
            Categoria categoria,
            int productos,
            int productosActivos,
            int combos,
            int combosActivos
    ) {

        return CategoriaResponse.builder()
                .id(categoria.getId())
                .nombre(categoria.getNombre())
                .descripcion(categoria.getDescripcion())
                .activo(!Boolean.FALSE.equals(categoria.getActivo()))
                .productos(productos)
                .productosActivos(productosActivos)
                .combos(combos)
                .combosActivos(combosActivos)
                .build();
    }

    /** Recorta los espacios; un texto vacio queda en null. */
    private static String limpiar(String texto) {

        if (texto == null) {
            return null;
        }
        String recortado = texto.trim();
        return recortado.isEmpty() ? null : recortado;
    }
}
