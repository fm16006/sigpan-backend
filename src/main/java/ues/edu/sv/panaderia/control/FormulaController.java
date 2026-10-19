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
import ues.edu.sv.panaderia.modelo.dto.request.FormulaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CostoUnitarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ExplosionMaterialesResponse;
import ues.edu.sv.panaderia.modelo.dto.response.FormulaResponse;
import ues.edu.sv.panaderia.service.CostoFormulaService;
import ues.edu.sv.panaderia.service.ExplosionMaterialesService;
import ues.edu.sv.panaderia.service.FormulaService;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/formulas")
@RequiredArgsConstructor
@Tag(
        name = "06. Fórmulas",
        description = "Operaciones para administrar las fórmulas de elaboración de productos"
)
public class FormulaController {

    private final FormulaService formulaService;
    private final CostoFormulaService costoFormulaService;
    private final ExplosionMaterialesService explosionMaterialesService;
    private final InventarioSucursalService inventarioSucursalService;

    @Operation(
            summary = "Crear fórmula",
            description = "Registra una nueva fórmula asociada a un producto"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Fórmula creada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto no encontrado"
            )
    })
    @PostMapping
    public ResponseEntity<FormulaResponse> crear(
            @Valid @RequestBody FormulaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(formulaService.crear(request));
    }

    @Operation(
            summary = "Listar fórmulas",
            description = "Obtiene todas las fórmulas registradas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Fórmulas obtenidas correctamente"
    )
    @GetMapping
    public ResponseEntity<List<FormulaResponse>> listar() {

        return ResponseEntity.ok(
                formulaService.listar()
        );
    }

    @Operation(
            summary = "Buscar fórmula por producto",
            description = "Obtiene la fórmula asociada a un producto"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Fórmula encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No existe una fórmula para el producto indicado"
            )
    })
    @GetMapping("/producto/{productoId}")
    public ResponseEntity<FormulaResponse> buscarPorProducto(
            @PathVariable Integer productoId
    ) {

        return ResponseEntity.ok(
                formulaService.buscarPorProducto(productoId)
        );
    }

    @Operation(
            summary = "Buscar fórmula por ID",
            description = "Obtiene una fórmula utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Fórmula encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Fórmula no encontrada"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<FormulaResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                formulaService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar fórmula",
            description = "Actualiza los datos de una fórmula existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Fórmula actualizada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Fórmula o producto no encontrado"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<FormulaResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody FormulaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                formulaService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar fórmula",
            description = "Elimina una fórmula utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Fórmula eliminada correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Fórmula no encontrada"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        formulaService.eliminar(id);

        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Costo unitario de una fórmula",
            description = "Calcula el costo total y unitario de la fórmula con el costo vigente de cada insumo"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Costo calculado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Fórmula no encontrada"
            )
    })
    @GetMapping("/{id}/costo-unitario")
    public ResponseEntity<CostoUnitarioResponse> costoUnitario(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                costoFormulaService.calcularCostoUnitario(id)
        );
    }

    @Operation(
            summary = "Explosion de materiales",
            description = "Calcula los insumos necesarios para producir una cantidad de unidades, "
                    + "con la merma esperada aplicada y la existencia actual de cada insumo"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Explosion calculada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "La cantidad debe ser mayor que cero"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "El producto no tiene una fórmula activa"
            )
    })
    @GetMapping("/producto/{productoId}/explosion")
    public ResponseEntity<ExplosionMaterialesResponse> explosion(
            @PathVariable Integer productoId,
            @RequestParam BigDecimal cantidad,
            @RequestParam(required = false) Integer sucursalId,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                explosionMaterialesService.explosionar(productoId, cantidad,
                        inventarioSucursalService.sucursalDe(sucursalId, InventarioSucursalService.usuarioDe(jwt)).getId())
        );
    }
}
