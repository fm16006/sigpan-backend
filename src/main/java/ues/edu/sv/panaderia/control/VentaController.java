package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.VentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.service.VentaService;

import java.util.List;

@RestController
@RequestMapping("/ventas")
@RequiredArgsConstructor
@Tag(
        name = "16. Ventas",
        description = "Operaciones para administrar las ventas de la panadería"
)
public class VentaController {

    private final VentaService ventaService;

    @Operation(
            summary = "Crear venta",
            description = "Registra una nueva venta en el sistema"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Venta creada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Usuario o información relacionada no encontrada"
            )
    })
    @PostMapping
    public ResponseEntity<VentaResponse> crear(
            @RequestBody VentaRequest request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ventaService.crear(request));
    }

    @Operation(
            summary = "Listar ventas",
            description = "Obtiene todas las ventas registradas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Ventas obtenidas correctamente"
    )
    @GetMapping
    public ResponseEntity<List<VentaResponse>> listar() {

        return ResponseEntity.ok(
                ventaService.listar()
        );
    }

    @Operation(
            summary = "Buscar venta por ID",
            description = "Obtiene una venta utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Venta encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Venta no encontrada"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<VentaResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                ventaService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Listar ventas por usuario",
            description = "Obtiene todas las ventas realizadas por un usuario específico"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Ventas del usuario obtenidas correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Usuario no encontrado"
            )
    })
    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<VentaResponse>> listarPorUsuario(
            @PathVariable Integer usuarioId
    ) {

        return ResponseEntity.ok(
                ventaService.listarPorUsuario(usuarioId)
        );
    }

    @Operation(
            summary = "Listar ventas por tipo",
            description = "Obtiene las ventas filtradas según el tipo de venta"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Ventas filtradas por tipo obtenidas correctamente"
    )
    @GetMapping("/tipo/{tipo}")
    public ResponseEntity<List<VentaResponse>> listarPorTipo(
            @PathVariable String tipo
    ) {

        return ResponseEntity.ok(
                ventaService.listarPorTipo(tipo)
        );
    }

    @Operation(
            summary = "Listar ventas por estado",
            description = "Obtiene las ventas filtradas según su estado"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Ventas filtradas por estado obtenidas correctamente"
    )
    @GetMapping("/estado/{estado}")
    public ResponseEntity<List<VentaResponse>> listarPorEstado(
            @PathVariable String estado
    ) {

        return ResponseEntity.ok(
                ventaService.listarPorEstado(estado)
        );
    }

    @Operation(
            summary = "Cambiar estado de venta",
            description = "Actualiza el estado de una venta existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Estado de la venta actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Venta no encontrada"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Estado inválido"
            )
    })
    @PatchMapping("/{id}/estado")
    public ResponseEntity<VentaResponse> cambiarEstado(
            @PathVariable Integer id,
            @RequestParam String estado
    ) {

        return ResponseEntity.ok(
                ventaService.cambiarEstado(id, estado)
        );
    }
}