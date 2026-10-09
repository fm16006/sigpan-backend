package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionDetalleResponse;
import ues.edu.sv.panaderia.service.ProduccionDetalleService;

import java.util.List;

@RestController
@RequestMapping("/produccion-detalle")
@RequiredArgsConstructor
@Tag(
        name = "11. Detalles de producción",
        description = "Operaciones para administrar las materias primas utilizadas en una producción"
)
public class ProduccionDetalleController {

    private final ProduccionDetalleService detalleService;

    @Operation(
            summary = "Crear detalle de producción",
            description = "Registra una materia prima utilizada en una producción"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Detalle de producción creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producción o materia prima no encontrada"
            )
    })
    @PostMapping
    public ResponseEntity<ProduccionDetalleResponse> crear(
            @RequestBody ProduccionDetalleRequest request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(detalleService.crear(request));
    }

    @Operation(
            summary = "Listar detalles de producción",
            description = "Obtiene todos los detalles de producción registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Detalles obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<ProduccionDetalleResponse>> listar() {

        return ResponseEntity.ok(
                detalleService.listar()
        );
    }

    @Operation(
            summary = "Buscar detalle por ID",
            description = "Obtiene un detalle de producción mediante su identificador"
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
    public ResponseEntity<ProduccionDetalleResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                detalleService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Listar detalles por producción",
            description = "Obtiene las materias primas utilizadas en una producción específica"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalles obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producción no encontrada"
            )
    })
    @GetMapping("/produccion/{produccionId}")
    public ResponseEntity<List<ProduccionDetalleResponse>> listarPorProduccion(
            @PathVariable Integer produccionId
    ) {

        return ResponseEntity.ok(
                detalleService.listarPorProduccion(produccionId)
        );
    }

    @Operation(
            summary = "Listar detalles por materia prima",
            description = "Obtiene las producciones donde se utilizó una materia prima específica"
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
    public ResponseEntity<List<ProduccionDetalleResponse>> listarPorMateriaPrima(
            @PathVariable Integer materiaPrimaId
    ) {

        return ResponseEntity.ok(
                detalleService.listarPorMateriaPrima(materiaPrimaId)
        );
    }

    @Operation(
            summary = "Actualizar detalle de producción",
            description = "Actualiza los datos de un detalle de producción"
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
                    description = "Detalle, producción o materia prima no encontrada"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<ProduccionDetalleResponse> actualizar(
            @PathVariable Integer id,
            @RequestBody ProduccionDetalleRequest request
    ) {

        return ResponseEntity.ok(
                detalleService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar detalle de producción",
            description = "Elimina un detalle de producción"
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
    ) {

        detalleService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}