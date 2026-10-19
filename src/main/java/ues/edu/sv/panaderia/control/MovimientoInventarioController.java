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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import ues.edu.sv.panaderia.service.InventarioSucursalService;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoInventarioRequest;
import ues.edu.sv.panaderia.modelo.dto.request.MovimientoProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoInventarioResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MovimientoProductoResponse;
import ues.edu.sv.panaderia.service.MovimientoInventarioService;

import java.util.List;

@RestController
@RequestMapping("/movimientos-inventario")
@RequiredArgsConstructor
@Tag(
        name = "09. Movimientos de inventario",
        description = "Operaciones para registrar y consultar movimientos de inventario de materias primas y productos"
)
public class MovimientoInventarioController {

    private final MovimientoInventarioService movimientoService;
    private final InventarioSucursalService inventarioSucursalService;

    @Operation(
            summary = "Registrar movimiento de inventario",
            description = "Registra un movimiento de inventario de materia prima, como una entrada, salida o ajuste"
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
    @PostMapping("/materia-prima")
    public ResponseEntity<MovimientoInventarioResponse> crear(
            @Valid @RequestBody MovimientoInventarioRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        if (request.getInventarioId() == null && request.getSucursalId() == null) {
            request.setSucursalId(inventarioSucursalService
                    .sucursalDe(null, InventarioSucursalService.usuarioDe(jwt)).getId());
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(movimientoService.registrarAjuste(request));
    }

    @Operation(
            summary = "Listar movimientos de materia primas",
            description = "Obtiene todos los movimientos de inventario registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Movimientos obtenidos correctamente"
    )
    @GetMapping("/materia-prima")
    public ResponseEntity<List<MovimientoInventarioResponse>> listar(
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                movimientoService.listar(alcance(sucursalId, todas, jwt))
        );
    }

    @Operation(
            summary = "Listar movimientos por materia prima",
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


    @GetMapping("/materia-prima/{materiaPrimaId}")
    public ResponseEntity<List<MovimientoInventarioResponse>> listarPorInventario(
            @PathVariable Integer materiaPrimaId,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                movimientoService.listarPorMateriaPrima(
                        materiaPrimaId,
                        alcance(sucursalId, todas, jwt)
                )
        );
    }

    @Operation(
            summary = "Listar movimientos por tipo",
            description = "Obtiene los movimientos filtrados por su tipo \n" +
                    "Tipos permitidos\n" +
                    "1. ENTRADA\n" +
                    "2. SALIDA"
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
    @GetMapping("/materia-prima/tipo/{tipo}")
    public ResponseEntity<List<MovimientoInventarioResponse>> listarPorTipo(
            @PathVariable String tipo,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                movimientoService.listarPorTipo(tipo, alcance(sucursalId, todas, jwt))
        );
    }


    @Operation(
            summary = "Registrar movimiento de inventario de productos",
            description = "Registra un movimiento de inventario de productos, como una entrada, salida o ajuste"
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
    @PostMapping("/producto")
    public ResponseEntity<MovimientoProductoResponse> crear(
            @Valid @RequestBody MovimientoProductoRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        if (request.getInventarioId() == null && request.getSucursalId() == null) {
            request.setSucursalId(inventarioSucursalService
                    .sucursalDe(null, InventarioSucursalService.usuarioDe(jwt)).getId());
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(movimientoService.registrarAjuste(request));
    }



    @Operation(
            summary = "Listar movimientos de productos",
            description = "Obtiene todos los movimientos de inventario registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Movimientos obtenidos correctamente"
    )
    @GetMapping("/producto")
    public ResponseEntity<List<MovimientoProductoResponse>> listarProductos(
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                movimientoService.listarProductos(alcance(sucursalId, todas, jwt))
        );
    }


    @Operation(
            summary = "Listar movimientos por tipo",
            description = "Obtiene los movimientos filtrados por su tipo\n" +
                    "Tipos disponibles\n" +
                    "1. ENTRADA\n" +
                    "2. SALIDA"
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
    @GetMapping("/producto/tipo/{tipo}")
    public ResponseEntity<List<MovimientoProductoResponse>> listarPorTipoProducto(
            @PathVariable String tipo,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                movimientoService.listarPorTipoProducto(tipo, alcance(sucursalId, todas, jwt))
        );
    }


    @Operation(
            summary = "Buscar movimiento por PRODUCTO",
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
    @GetMapping("/producto/{productoId}")
    public ResponseEntity<List<MovimientoProductoResponse>> buscarPorIdProducto(
            @PathVariable Integer productoId,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                movimientoService.buscarPorIdProducto(productoId, alcance(sucursalId, todas, jwt))
        );
    }

    /** Sin parametros: la sucursal del usuario; con {@code todas=true}, el kardex de todas las sucursales. */
    private Integer alcance(Integer sucursalId, boolean todas, Jwt jwt) {

        return inventarioSucursalService.alcance(sucursalId, todas, InventarioSucursalService.usuarioDe(jwt));
    }
}
