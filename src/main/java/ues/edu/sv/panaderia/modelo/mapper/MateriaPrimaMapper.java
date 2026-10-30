package ues.edu.sv.panaderia.modelo.mapper;

import java.math.BigDecimal;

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
                .precio(request.getPrecio())
                .activo(true)
                .stockMinimo(request.getStockMinimo() == null ? BigDecimal.ZERO : request.getStockMinimo())
                .puntoReorden(request.getPuntoReorden() == null ? BigDecimal.ZERO : request.getPuntoReorden())
                .cantidadReorden(request.getCantidadReorden())
                .build();
    }

    public void updateEntity(
            MateriaPrima materiaPrima,
            MateriaPrimaRequest request
    ) {

        materiaPrima.setNombre(request.getNombre());
        materiaPrima.setDescripcion(request.getDescripcion());
        materiaPrima.setUnidadMedida(request.getUnidadMedida());
        materiaPrima.setPrecio(request.getPrecio());
        if (request.getStockMinimo() != null) {
            materiaPrima.setStockMinimo(request.getStockMinimo());
        }
        if (request.getPuntoReorden() != null) {
            materiaPrima.setPuntoReorden(request.getPuntoReorden());
        }
        materiaPrima.setCantidadReorden(request.getCantidadReorden());
    }

    public MateriaPrimaResponse toResponse(
            MateriaPrima materiaPrima
    ) {

        return MateriaPrimaResponse.builder()
                .id(materiaPrima.getId())
                .nombre(materiaPrima.getNombre())
                .descripcion(materiaPrima.getDescripcion())
                .unidadMedida(materiaPrima.getUnidadMedida())
                .precio(materiaPrima.getPrecio())
                .activo(materiaPrima.getActivo())
                .stockMinimo(materiaPrima.getStockMinimo())
                .puntoReorden(materiaPrima.getPuntoReorden())
                .cantidadReorden(materiaPrima.getCantidadReorden())
                .build();
    }
}
