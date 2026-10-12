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
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.service.MovimientoInventarioService;

import java.util.List;

@RestController
@RequestMapping("/movimientos-inventario")
@RequiredArgsConstructor
@Tag(
        name = "09. Movimientos de inventario",
        description = "Operaciones para registrar y consultar movimientos de inventario"
)
public class MovimientoInventarioController {

    private final MovimientoInventarioService movimientoService;

    @Operation(
            summary = "Registrar movimiento de inventario",
            description = "Registra un movimiento de inventario, como una entrada, salida o ajuste"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Movimiento registrado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos o stock insuficiente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @PostMapping
    public ResponseEntity<MovimientoInventarioResponse> crear(
            @RequestBody MovimientoInventarioRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(movimientoService.crear(request));
    }

    @Operation(
            summary = "Listar movimientos",
            description = "Obtiene todos los movimientos de inventario registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Movimientos obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<MovimientoInventarioResponse>> listar() {

        return ResponseEntity.ok(
                movimientoService.listar()
        );
    }

    @Operation(
            summary = "Listar movimientos por inventario",
            description = "Obtiene el historial de movimientos asociados a un inventario"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Movimientos obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @GetMapping("/inventario/{inventarioId}")
    public ResponseEntity<List<MovimientoInventarioResponse>> listarPorInventario(
            @PathVariable Integer inventarioId
    ) {

        return ResponseEntity.ok(
                movimientoService.listarPorInventario(
                        inventarioId
                )
        );
    }

    @Operation(
            summary = "Listar movimientos por tipo",
            description = "Obtiene los movimientos filtrados por su tipo"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Movimientos obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Tipo de movimiento inválido"
            )
    })
    @GetMapping("/tipo/{tipo}")
    public ResponseEntity<List<MovimientoInventarioResponse>> listarPorTipo(
            @PathVariable String tipo
    ) {

        return ResponseEntity.ok(
                movimientoService.listarPorTipo(tipo)
        );
    }

    @Operation(
            summary = "Buscar movimiento por ID",
            description = "Obtiene un movimiento de inventario utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Movimiento encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Movimiento no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<MovimientoInventarioResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                movimientoService.buscarPorId(id)
        );
    }
}
