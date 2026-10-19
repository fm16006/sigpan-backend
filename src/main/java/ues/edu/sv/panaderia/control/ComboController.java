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
import ues.edu.sv.panaderia.modelo.dto.response.ComboPosResponse;
import ues.edu.sv.panaderia.service.InventarioSucursalService;
import ues.edu.sv.panaderia.modelo.dto.request.ComboRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboResponse;
import ues.edu.sv.panaderia.service.ComboService;

import java.util.List;

@RestController
@RequestMapping("/combos")
@RequiredArgsConstructor
@Tag(
        name = "14. Combos",
        description = "Operaciones para administrar los combos de productos de la panadería"
)
public class ComboController {

    private final ComboService comboService;

    @Operation(
            summary = "Crear combo",
            description = "Registra un nuevo combo de productos"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Combo creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            )
    })
    @PostMapping
    public ResponseEntity<ComboResponse> crear(
            @Valid @RequestBody ComboRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(comboService.crear(request));
    }

    @Operation(
            summary = "Listar combos",
            description = "Obtiene todos los combos registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Combos obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<ComboResponse>> listar() {

        return ResponseEntity.ok(
                comboService.listar()
        );
    }

    @Operation(
            summary = "Listar combos activos",
            description = "Obtiene únicamente los combos que se encuentran activos"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Combos activos obtenidos correctamente"
    )
    @GetMapping("/activos")
    public ResponseEntity<List<ComboResponse>> listarActivos() {

        return ResponseEntity.ok(
                comboService.listarActivos()
        );
    }

    @Operation(
            summary = "Combos vendibles en el punto de venta",
            description = "Solo personal del punto de venta (administrador, cajero). Devuelve los combos activos cuyos "
                    + "productos están activos y habilitados en el POS, con sus líneas, su categoría y cuántos combos "
                    + "alcanzan con la existencia de la sucursal (?sucursalId=N; por defecto la del usuario)."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Combos del punto de venta obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Sucursal no encontrada"
            )
    })
    @GetMapping("/pos")
    public ResponseEntity<List<ComboPosResponse>> listarParaPos(
            @RequestParam(required = false) Integer sucursalId,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                comboService.listarParaPos(sucursalId, InventarioSucursalService.usuarioDe(jwt))
        );
    }

    @Operation(
            summary = "Buscar combo por ID",
            description = "Obtiene un combo utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Combo encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Combo no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<ComboResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                comboService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar combo",
            description = "Actualiza los datos de un combo existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Combo actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Combo no encontrado"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<ComboResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody ComboRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                comboService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar combo",
            description = "Elimina un combo utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Combo eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Combo no encontrado"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        comboService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
