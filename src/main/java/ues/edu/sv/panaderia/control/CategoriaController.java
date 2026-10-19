package ues.edu.sv.panaderia.control;

import jakarta.validation.Valid;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.CategoriaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CategoriaResponse;
import ues.edu.sv.panaderia.service.CategoriaService;

import java.util.List;

@RestController
@RequestMapping("/categorias")
@RequiredArgsConstructor
@Tag(
        name = "03. Categorías",
        description = "Operaciones para administrar las categorías de productos"
)
public class CategoriaController {

    private final CategoriaService categoriaService;

    @Operation(
            summary = "Crear categoría",
            description = "Registra una nueva categoría de productos"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Categoría creada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            )
    })
    @PostMapping
    public ResponseEntity<CategoriaResponse> crear(
            @Valid @RequestBody CategoriaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(categoriaService.crear(request));
    }

    @Operation(
            summary = "Listar categorías",
            description = "Obtiene todas las categorías (activas e inactivas) con la cantidad de productos y de combos que usa cada una"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Categorías obtenidas correctamente"
    )
    @GetMapping
    public ResponseEntity<List<CategoriaResponse>> listar() {

        return ResponseEntity.ok(
                categoriaService.listar()
        );
    }

    @Operation(
            summary = "Buscar categoría",
            description = "Obtiene una categoría utilizando su ID"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Categoría encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Categoría no encontrada"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<CategoriaResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                categoriaService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar categoría",
            description = "Actualiza los datos de una categoría existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Categoría actualizada correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Categoría no encontrada"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<CategoriaResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody CategoriaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                categoriaService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Desactivar categoría",
            description = "Desactiva una categoría (no se borra: sus productos, combos y ventas históricas la conservan). "
                    + "Se reactiva con PATCH /categorias/{id}/activar. Queda en la bitácora con el valor anterior y el posterior."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Categoría desactivada correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Categoría no encontrada"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        categoriaService.desactivar(id);

        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Reactivar categoría",
            description = "Vuelve a activar una categoría desactivada. Queda en la bitácora con el valor anterior y el posterior."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Categoría reactivada correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Categoría no encontrada"
            )
    })
    @PatchMapping("/{id}/activar")
    public ResponseEntity<CategoriaResponse> activar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        return ResponseEntity.ok(categoriaService.activar(id));
    }
}
