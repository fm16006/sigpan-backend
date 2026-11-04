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
import ues.edu.sv.panaderia.modelo.dto.request.ProduccionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProduccionResponse;
import ues.edu.sv.panaderia.service.ProduccionService;

import java.util.List;

@RestController
@RequestMapping("/producciones")
@RequiredArgsConstructor
@Tag(
        name = "10. Producción",
        description = "Operaciones para administrar la producción de productos de la panadería"
)
public class ProduccionController {

    private final ProduccionService produccionService;

    @Operation(
            summary = "Crear producción",
            description = "Registra una nueva producción de un producto" +
                    "Estado permitidos" +
                    "1. CREADO(Estado inicial),\n" +
                    "2. PRODUCION(se esta realizando),\n" +
                    "3. TERMINADO(producion se ha realizado),\n" +
                    "4. CANCELADO(producion no ha entrado en producion o se ha cancelado),"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Producción creada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos o producción no válida"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto o recurso relacionado no encontrado"
            )
    })
    @PostMapping
    public ResponseEntity<ProduccionResponse> crear(
            @Valid @RequestBody ProduccionRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(produccionService.crear(request));
    }

    @Operation(
            summary = "Listar producciones",
            description = "Obtiene todas las producciones registradas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Producciones obtenidas correctamente"
    )
    @GetMapping
    public ResponseEntity<List<ProduccionResponse>> listar() {

        return ResponseEntity.ok(
                produccionService.listar()
        );
    }

    @Operation(
            summary = "Listar producciones por producto",
            description = "Obtiene todas las producciones realizadas para un producto específico"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Producciones obtenidas correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto no encontrado"
            )
    })
    @GetMapping("/producto/{productoId}")
    public ResponseEntity<List<ProduccionResponse>> listarPorProducto(
            @PathVariable Integer productoId
    ) {

        return ResponseEntity.ok(
                produccionService.listarPorProducto(productoId)
        );
    }

    @Operation(
            summary = "Listar producciones por estado",
            description = "Obtiene las producciones filtradas por estado"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Producciones obtenidas correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Estado inválido"
            )
    })
    @GetMapping("/estado/{estado}")
    public ResponseEntity<List<ProduccionResponse>> listarPorEstado(
            @PathVariable String estado
    ) {

        return ResponseEntity.ok(
                produccionService.listarPorEstado(estado)
        );
    }

    @Operation(
            summary = "Buscar producción por ID",
            description = "Obtiene una producción utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Producción encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producción no encontrada"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<ProduccionResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                produccionService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Cambiar estado de producción",
            description = "Actualiza el estado de una producción existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Estado actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Estado inválido"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producción no encontrada"
            )
    })
    @PatchMapping("/{id}/estado")
    public ResponseEntity<ProduccionResponse> cambiarEstado(
            @PathVariable Integer id,
            @RequestParam String estado,
            @RequestParam(required = false) java.math.BigDecimal cantidadObtenida
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                produccionService.cambiarEstado(id, estado, cantidadObtenida)
        );
    }

    /** DEF-23: insumos que descargara la orden, con la version de la formula con que se confirmo. */
    @Operation(
            summary = "Vista previa de insumos de una orden",
            description = "Explosión de materiales de la orden con la versión de la fórmula con que se confirmó, "
                    + "contra la existencia de hoy"
    )
    @GetMapping("/{id}/explosion")
    public ResponseEntity<ues.edu.sv.panaderia.modelo.dto.response.ExplosionMaterialesResponse> explosion(
            @PathVariable Integer id) {

        return ResponseEntity.ok(produccionService.explosion(id));
    }

    /** DEF-23: costo de la orden con la version de su formula y el costo vigente de los insumos. */
    @Operation(
            summary = "Costo de una orden",
            description = "Costo total y unitario con la versión de la fórmula con que se confirmó la orden"
    )
    @GetMapping("/{id}/costo")
    public ResponseEntity<ues.edu.sv.panaderia.modelo.dto.response.CostoUnitarioResponse> costo(
            @PathVariable Integer id) {

        return ResponseEntity.ok(produccionService.costo(id));
    }

    /** HU-22: faltantes para producir esa cantidad de lotes. */
    @GetMapping("/factibilidad")
    public ResponseEntity<java.util.List<ues.edu.sv.panaderia.excepcion.InsumosInsuficientesException.Faltante>> factibilidad(
            @RequestParam Integer formulaId,
            @RequestParam Integer cantidad) {

        return ResponseEntity.ok(produccionService.factibilidad(formulaId, cantidad));
    }

    @Operation(
            summary = "Eliminar producción",
            description = "Elimina una producción utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Producción eliminada correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producción no encontrada"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) {

        produccionService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
