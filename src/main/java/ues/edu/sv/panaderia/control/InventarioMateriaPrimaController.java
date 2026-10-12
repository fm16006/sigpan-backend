package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.service.InventarioMateriaPrimaService;

import java.util.List;

@RestController
@RequestMapping("/inventarios")
@RequiredArgsConstructor
@Tag(
        name = "08. Inventario de materias primas",
        description = "Operaciones para administrar el inventario de materias primas " +
                "posibles estados " +
                "1. ENTRADA(entrada de materia prima)"+
                "2. SALIDA(uso o eliminacion de materia prima)"
)
public class InventarioMateriaPrimaController {

    private final InventarioMateriaPrimaService inventarioService;

    @Operation(
            summary = "Crear inventario de materia prima",
            description = "Crea el registro de inventario asociado a una materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Inventario creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Materia prima no encontrada"
            )
    })
    @PostMapping
    public ResponseEntity<InventarioMateriaPrimaResponse> crear(
            @RequestBody InventarioMateriaPrimaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(inventarioService.crear(request));
    }

    @Operation(
            summary = "Listar inventarios",
            description = "Obtiene todos los inventarios de materias primas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Inventarios obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<InventarioMateriaPrimaResponse>> listar() {

        return ResponseEntity.ok(
                inventarioService.listar()
        );
    }

    @Operation(
            summary = "Buscar inventario por materia prima",
            description = "Obtiene el inventario asociado a una materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario o materia prima no encontrada"
            )
    })
    @GetMapping("/materia-prima/{materiaPrimaId}")
    public ResponseEntity<InventarioMateriaPrimaResponse> buscarPorMateriaPrima(
            @PathVariable Integer materiaPrimaId
    ) {

        return ResponseEntity.ok(
                inventarioService.buscarPorMateriaPrima(
                        materiaPrimaId
                )
        );
    }

    @Operation(
            summary = "Buscar inventario por ID",
            description = "Obtiene un inventario utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<InventarioMateriaPrimaResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                inventarioService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar inventario",
            description = "Actualiza los datos del inventario de una materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<InventarioMateriaPrimaResponse> actualizar(
            @PathVariable Integer id,
            @RequestBody InventarioMateriaPrimaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                inventarioService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar inventario",
            description = "Elimina un registro de inventario"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Inventario eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        inventarioService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
