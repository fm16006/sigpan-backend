package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.VentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CorteCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.service.VentaService;

import java.time.LocalDate;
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
    ) throws JsonProcessingException {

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
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                ventaService.cambiarEstadoPedido(id, estado)
        );
    }

    @Operation(
            summary = "Registrar pedido en linea",
            description = "Crea el pedido del cliente de la sesion con todas sus lineas"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pedido registrado"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PostMapping("/pedido")
    public ResponseEntity<VentaResponse> registrarPedido(
            @Valid @RequestBody RegistroVentaRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ventaService.registrarPedido(request, usuarioId(jwt)));
    }

    @Operation(
            summary = "Registrar venta de mostrador",
            description = "Venta del punto de venta, a nombre del cajero de la sesion"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Venta registrada"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PostMapping("/mostrador")
    public ResponseEntity<VentaResponse> registrarMostrador(
            @Valid @RequestBody RegistroVentaRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ventaService.registrarMostrador(request, usuarioId(jwt)));
    }

    @Operation(
            summary = "Mis pedidos",
            description = "Pedidos del usuario de la sesion, del mas reciente al mas antiguo"
    )
    @ApiResponse(responseCode = "200", description = "Pedidos obtenidos")
    @GetMapping("/mis-pedidos")
    public ResponseEntity<List<VentaResponse>> misPedidos(
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(ventaService.misPedidos(usuarioId(jwt)));
    }

    @Operation(
            summary = "Pedidos en linea",
            description = "Cola de pedidos para despacho, con sus lineas"
    )
    @ApiResponse(responseCode = "200", description = "Pedidos obtenidos")
    @GetMapping("/pedidos")
    public ResponseEntity<List<VentaResponse>> pedidosEnLinea() {

        return ResponseEntity.ok(ventaService.pedidosEnLinea());
    }

    @Operation(
            summary = "Corte de caja",
            description = "Ventas de mostrador del dia. El cajero ve solo las suyas; el administrador, todas"
    )
    @ApiResponse(responseCode = "200", description = "Corte calculado")
    @GetMapping("/corte")
    public ResponseEntity<CorteCajaResponse> corte(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @AuthenticationPrincipal Jwt jwt
    ) {

        boolean esAdmin = Roles.ADMINISTRADOR.equals(jwt.getClaimAsString(SeguridadConfig.CLAIM_ROL));

        return ResponseEntity.ok(ventaService.corte(
                fecha != null ? fecha : LocalDate.now(),
                esAdmin ? null : usuarioId(jwt)
        ));
    }

    private Integer usuarioId(Jwt jwt) {

        return Integer.valueOf(jwt.getSubject());
    }
}
