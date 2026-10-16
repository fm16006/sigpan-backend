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
import ues.edu.sv.panaderia.modelo.dto.request.FormulaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaDetalleResponse;
import ues.edu.sv.panaderia.service.FormulaDetalleService;

import java.util.List;

@RestController
@RequestMapping("/formula-detalles")
@RequiredArgsConstructor
@Tag(
        name = "07. Detalles de fórmulas",
        description = "Operaciones para administrar las materias primas utilizadas en cada fórmula"
)
public class FormulaDetalleController {

    private final FormulaDetalleService formulaDetalleService;

    @Operation(
            summary = "Agregar detalle a una fórmula",
            description = "Asocia una materia prima a una fórmula indicando la cantidad requerida"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Detalle de fórmula creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Fórmula o materia prima no encontrada"
            )
    })
    @PostMapping
    public ResponseEntity<FormulaDetalleResponse> crear(
            @Valid @RequestBody FormulaDetalleRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(formulaDetalleService.crear(request));
    }

    @Operation(
            summary = "Listar detalles de fórmulas",
            description = "Obtiene todos los detalles de fórmulas registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Detalles obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<FormulaDetalleResponse>> listar() {

        return ResponseEntity.ok(
                formulaDetalleService.listar()
        );
    }

    @Operation(
            summary = "Listar detalles por fórmula",
            description = "Obtiene todas las materias primas asociadas a una fórmula"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalles obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Fórmula no encontrada"
            )
    })
    @GetMapping("/formula/{formulaId}")
    public ResponseEntity<List<FormulaDetalleResponse>> listarPorFormula(
            @PathVariable Integer formulaId
    ) {

        return ResponseEntity.ok(
                formulaDetalleService.listarPorFormula(formulaId)
        );
    }

    @Operation(
            summary = "Listar detalles por materia prima",
            description = "Obtiene las fórmulas que utilizan una determinada materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalles obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Materia prima no encontrada"
            )
    })
    @GetMapping("/materia-prima/{materiaPrimaId}")
    public ResponseEntity<List<FormulaDetalleResponse>> listarPorMateriaPrima(
            @PathVariable Integer materiaPrimaId
    ) {

        return ResponseEntity.ok(
                formulaDetalleService.listarPorMateriaPrima(
                        materiaPrimaId
                )
        );
    }

    @Operation(
            summary = "Buscar detalle por ID",
            description = "Obtiene un detalle de fórmula utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalle encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<FormulaDetalleResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                formulaDetalleService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar detalle de fórmula",
            description = "Actualiza la cantidad de materia prima utilizada en una fórmula"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalle actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle, fórmula o materia prima no encontrada"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<FormulaDetalleResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody FormulaDetalleRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                formulaDetalleService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar detalle de fórmula",
            description = "Elimina un detalle de fórmula"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Detalle eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle no encontrado"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        formulaDetalleService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}

