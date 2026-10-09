package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.VentaDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.VentaDetalleResponse;
import ues.edu.sv.panaderia.service.VentaDetalleService;

import java.util.List;

@RestController
@RequestMapping("/ventas-detalle")
@RequiredArgsConstructor
@Tag(
        name = "17. Ventas - Detalle",
        description = "Operaciones para administrar los detalles de las ventas de la panadería"
)
public class VentaDetalleController {

    private final VentaDetalleService detalleService;

    @Operation(
            summary = "Crear detalle de venta",
            description = "Registra un nuevo detalle asociado a una venta"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Detalle de venta creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Venta o producto no encontrado"
            )
    })
    @PostMapping
    public ResponseEntity<VentaDetalleResponse> crear(
            @RequestBody VentaDetalleRequest request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(detalleService.crear(request));
    }

    @Operation(
            summary = "Listar detalles de venta",
            description = "Obtiene todos los detalles de venta registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Detalles de venta obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<VentaDetalleResponse>> listar() {

        return ResponseEntity.ok(
                detalleService.listar()
        );
    }

    @Operation(
            summary = "Buscar detalle de venta por ID",
            description = "Obtiene un detalle de venta utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalle de venta encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle de venta no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<VentaDetalleResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                detalleService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Listar detalles por venta",
            description = "Obtiene todos los detalles asociados a una venta específica"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalles de la venta obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Venta no encontrada"
            )
    })
    @GetMapping("/venta/{ventaId}")
    public ResponseEntity<List<VentaDetalleResponse>> listarPorVenta(
            @PathVariable Integer ventaId
    ) {

        return ResponseEntity.ok(
                detalleService.listarPorVenta(ventaId)
        );
    }

    @Operation(
            summary = "Actualizar detalle de venta",
            description = "Actualiza los datos de un detalle de venta existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalle de venta actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle de venta no encontrado"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<VentaDetalleResponse> actualizar(
            @PathVariable Integer id,
            @RequestBody VentaDetalleRequest request
    ) {

        return ResponseEntity.ok(
                detalleService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar detalle de venta",
            description = "Elimina un detalle de venta utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Detalle de venta eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle de venta no encontrado"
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