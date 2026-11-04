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
import ues.edu.sv.panaderia.modelo.dto.response.CorteCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CotizacionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.MasVendidoResponse;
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
    private final ues.edu.sv.panaderia.service.ConsultasVentaService consultasVentaService;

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
            summary = "Listar los tipos de ventas",
            description = "Obtiene los tipo de venta disponibles"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Tipos de venta obtenidos correctamente"
    )
    @GetMapping("/tipo")
    public ResponseEntity<List<String>> listarTipos() {

        return ResponseEntity.ok(
                ventaService.listarTipos()
        );
    }

    @Operation(
            summary = "Listar ventas por tipo",
            description = "Obtiene las ventas filtradas según el tipo de venta: EN_LINEA, MOSTRADOR o ENCARGO"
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
            @RequestParam String estado,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                ventaService.cambiarEstadoPedido(id, estado, usuarioId(jwt))
        );
    }

    @Operation(
            summary = "Avanzar pedido",
            description = "Lleva el pedido a su siguiente estado (siguienteEstado en la respuesta)"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido avanzado"),
            @ApiResponse(responseCode = "409", description = "El pedido ya termino")
    })
    @PatchMapping("/{id}/avanzar")
    public ResponseEntity<VentaResponse> avanzar(
            @PathVariable Integer id,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity.ok(ventaService.avanzarPedido(id, usuarioId(jwt)));
    }

    @Operation(
            summary = "Seguimiento de pedido",
            description = "Consulta publica con el numero de pedido y el correo de la cuenta; incluye la linea de tiempo"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido encontrado"),
            @ApiResponse(responseCode = "404", description = "No coincide el numero con el correo")
    })
    @GetMapping("/seguimiento")
    public ResponseEntity<VentaResponse> seguimiento(
            @RequestParam Integer numero,
            @RequestParam String correo
    ) {

        return ResponseEntity.ok(ventaService.seguimiento(numero, correo));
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
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ventaService.registrarPedido(request, usuarioId(jwt)));
    }

    @Operation(
            summary = "Registrar venta de mostrador",
            description = "Venta del punto de venta, a nombre del cajero de la sesion. "
                    + "cajaId es opcional (por defecto, la primera caja activa)"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Venta registrada"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PostMapping("/mostrador")
    public ResponseEntity<VentaResponse> registrarMostrador(
            @Valid @RequestBody RegistroVentaRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ventaService.registrarMostrador(request, usuarioId(jwt)));
    }

    @Operation(
            summary = "Registrar venta POR ENCARGO",
            description = "Venta del punto de venta, para encargos"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Venta registrada"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PostMapping("/encargo/{clienteId}")
    public ResponseEntity<VentaResponse> registrarEncargo(
            @Valid @RequestBody RegistroVentaRequest request,
            @PathVariable Integer clienteId,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ventaService.registrarEncargo(request, clienteId, usuarioId(jwt)));
    }

    @Operation(
            summary = "Cotizar canasta",
            description = "Aplica el motor de promociones a las lineas y devuelve descuentos, regla ganadora y reglas descartadas. No guarda nada"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cotizacion calculada"),
            @ApiResponse(responseCode = "404", description = "Producto no existe"),
            @ApiResponse(responseCode = "400", description = "Producto no disponible")
    })
    @PostMapping("/cotizar")
    public ResponseEntity<CotizacionResponse> cotizar(
            @Valid @RequestBody RegistroVentaRequest request
    ) {

        return ResponseEntity.ok(consultasVentaService.conSugerencias(ventaService.cotizar(request), request.getLineas()));
    }

    @Operation(
            summary = "Mas vendidos",
            description = "Productos activos mas vendidos en los ultimos dias (por defecto 30), para la cuadricula del POS"
    )
    @GetMapping("/mas-vendidos")
    public ResponseEntity<List<MasVendidoResponse>> masVendidos(
            @RequestParam(defaultValue = "30") int dias,
            @RequestParam(defaultValue = "12") int limite
    ) {

        return ResponseEntity.ok(ventaService.masVendidos(dias, limite));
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
    public ResponseEntity<List<VentaResponse>> pedidosEnLinea(
            @RequestParam(defaultValue = "false") boolean enCurso
    ) {

        return ResponseEntity.ok(ventaService.pedidosEnLinea(enCurso));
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
                usuarioId(jwt),
                esAdmin
        ));
    }

    private Integer usuarioId(Jwt jwt) {

        return Integer.valueOf(jwt.getSubject());
    }
}
