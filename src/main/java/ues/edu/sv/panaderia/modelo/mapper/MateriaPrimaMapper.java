package ues.edu.sv.panaderia.modelo.mapper;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;

@Component
public class MateriaPrimaMapper {

    public MateriaPrima toEntity(MateriaPrimaRequest request) {

        return MateriaPrima.builder()
                .nombre(request.getNombre())
                .descripcion(request.getDescripcion())
                .unidadMedida(request.getUnidadMedida())
                .stock(request.getStock())
                .stockMinimo(request.getStockMinimo())
                .precio(request.getPrecio())
                .activo(true)
                .build();
    }

    public void updateEntity(
            MateriaPrima materiaPrima,
            MateriaPrimaRequest request
    ) {

        materiaPrima.setNombre(request.getNombre());
        materiaPrima.setDescripcion(request.getDescripcion());
        materiaPrima.setUnidadMedida(request.getUnidadMedida());
        materiaPrima.setStock(request.getStock());
        materiaPrima.setStockMinimo(request.getStockMinimo());
        materiaPrima.setPrecio(request.getPrecio());
    }

    public MateriaPrimaResponse toResponse(
            MateriaPrima materiaPrima
    ) {

        return MateriaPrimaResponse.builder()
                .id(materiaPrima.getId())
                .nombre(materiaPrima.getNombre())
                .descripcion(materiaPrima.getDescripcion())
                .unidadMedida(materiaPrima.getUnidadMedida())
                .stock(materiaPrima.getStock())
                .stockMinimo(materiaPrima.getStockMinimo())
                .precio(materiaPrima.getPrecio())
                .activo(materiaPrima.getActivo())
                .build();
    }
}
