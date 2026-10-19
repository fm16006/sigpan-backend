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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.service.InventarioSucursalService;
import ues.edu.sv.panaderia.modelo.dto.request.MateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MateriaPrimaResponse;
import ues.edu.sv.panaderia.service.MateriaPrimaService;

import java.util.List;

@RestController
@RequestMapping("/materias-primas")
@RequiredArgsConstructor
@Tag(
        name = "05. Materias Primas",
        description = "Operaciones para administrar las materias primas utilizadas en la producción"
)
public class MateriaPrimaController {

    private final MateriaPrimaService materiaPrimaService;
    private final InventarioSucursalService inventarioSucursalService;

    @Operation(
            summary = "Crear materia prima",
            description = "Registra una nueva materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Materia prima creada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            )
    })
    @PostMapping
    public ResponseEntity<MateriaPrimaResponse> crear(
            @Valid @RequestBody MateriaPrimaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(materiaPrimaService.crear(request));
    }

    @Operation(
            summary = "Listar materias primas",
            description = "Obtiene todas las materias primas registradas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Materias primas obtenidas correctamente"
    )
    @GetMapping
    public ResponseEntity<List<MateriaPrimaResponse>> listar() {

        return ResponseEntity.ok(
                materiaPrimaService.listar()
        );
    }

    @Operation(
            summary = "Listar materias primas activas",
            description = "Obtiene únicamente las materias primas que se encuentran activas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Materias primas activas obtenidas correctamente"
    )
    @GetMapping("/activas")
    public ResponseEntity<List<MateriaPrimaResponse>> listarActivas() {

        return ResponseEntity.ok(
                materiaPrimaService.listarActivas()
        );
    }

    @Operation(
            summary = "Listar materias primas con stock bajo",
            description = "Obtiene las materias primas cuyo inventario se encuentra por debajo del stock mínimo en la sucursal del usuario (?sucursalId=N otra sucursal, ?todas=true la suma de todas)"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Materias primas con stock bajo obtenidas correctamente"
    )
    @GetMapping("/stock-bajo")
    public ResponseEntity<List<MateriaPrimaResponse>> listarStockBajo(
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                materiaPrimaService.listarStockBajo(inventarioSucursalService.alcance(
                        sucursalId, todas, InventarioSucursalService.usuarioDe(jwt)))
        );
    }

    @Operation(
            summary = "Buscar materia prima",
            description = "Obtiene una materia prima utilizando su ID"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Materia prima encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Materia prima no encontrada"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<MateriaPrimaResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                materiaPrimaService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar materia prima",
            description = "Actualiza los datos de una materia prima existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Materia prima actualizada correctamente"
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
    @PutMapping("/{id}")
    public ResponseEntity<MateriaPrimaResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody MateriaPrimaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                materiaPrimaService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar materia prima",
            description = "Elimina una materia prima utilizando su ID"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Materia prima eliminada correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Materia prima no encontrada"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        materiaPrimaService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
