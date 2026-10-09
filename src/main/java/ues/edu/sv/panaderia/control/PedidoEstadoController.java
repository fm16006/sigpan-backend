package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.PedidoEstadoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PedidoEstadoResponse;
import ues.edu.sv.panaderia.service.PedidoEstadoService;

import java.util.List;

@RestController
@RequestMapping("/pedido-estados")
@RequiredArgsConstructor
@Tag(
        name = "18. Pedidos - Estados",
        description = "Operaciones para administrar los estados asociados a los pedidos de la panadería"
)
public class PedidoEstadoController {

    private final PedidoEstadoService estadoService;

    @Operation(
            summary = "Crear estado de pedido",
            description = "Registra un nuevo estado asociado a un pedido o venta"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Estado de pedido creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Los datos enviados son inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "La venta o pedido asociado no existe"
            )
    })
    @PostMapping
    public ResponseEntity<PedidoEstadoResponse> crear(
            @RequestBody PedidoEstadoRequest request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(estadoService.crear(request));
    }

    @Operation(
            summary = "Listar estados de pedidos",
            description = "Obtiene todos los estados de pedidos registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Estados de pedidos obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<PedidoEstadoResponse>> listar() {

        return ResponseEntity.ok(
                estadoService.listar()
        );
    }

    @Operation(
            summary = "Buscar estado de pedido por ID",
            description = "Obtiene un estado de pedido mediante su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Estado de pedido encontrado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Estado de pedido no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<PedidoEstadoResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                estadoService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Listar estados por venta",
            description = "Obtiene todos los estados asociados a una venta específica"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Estados de la venta obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "La venta especificada no existe"
            )
    })
    @GetMapping("/venta/{ventaId}")
    public ResponseEntity<List<PedidoEstadoResponse>> listarPorVenta(
            @PathVariable Integer ventaId
    ) {

        return ResponseEntity.ok(
                estadoService.listarPorVenta(ventaId)
        );
    }

    @Operation(
            summary = "Eliminar estado de pedido",
            description = "Elimina un estado de pedido mediante su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Estado de pedido eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Estado de pedido no encontrado"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) {

        estadoService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
