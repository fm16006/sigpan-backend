package ues.edu.sv.panaderia.modelo.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Una pagina de resultados con el total, para listados que no caben en una sola respuesta. Los nombres siguen el
 * contrato {@code Page<T>} que ya define el frontend ({@code core/models/api.model.ts}).
 */
public record PaginaResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <E, T> PaginaResponse<T> de(Page<E> pagina, Function<E, T> convertir) {

        return new PaginaResponse<>(pagina.getContent().stream().map(convertir).toList(),
                pagina.getNumber(), pagina.getSize(), pagina.getTotalElements(), pagina.getTotalPages());
    }
}
