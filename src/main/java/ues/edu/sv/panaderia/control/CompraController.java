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
import ues.edu.sv.panaderia.service.InventarioSucursalService;
import ues.edu.sv.panaderia.modelo.dto.request.CompraRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CompraItemResponse;
import ues.edu.sv.panaderia.modelo.dto.response.CompraResponse;
import ues.edu.sv.panaderia.service.CompraService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/compras")
@RequiredArgsConstructor
@Tag(
        name = "22. Compras",
        description = "Compras a proveedores: cada línea registra una entrada de inventario"
)
public class CompraController {

    private final CompraService compraService;

    @Operation(
            summary = "Registrar compra",
            description = "Registra la compra y una ENTRADA de inventario por línea (materia prima o producto de reventa), "
                    + "actualizando el costo promedio, todo en una transacción"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Compra registrada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, proveedor inactivo o producto no revendible"),
            @ApiResponse(responseCode = "404", description = "Proveedor, materia prima o producto no encontrado"),
            @ApiResponse(responseCode = "409", description = "El proveedor ya tiene una compra con ese número de documento")
    })
    @PostMapping
    public ResponseEntity<CompraResponse> registrar(
            @Valid @RequestBody CompraRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(compraService.registrar(request, InventarioSucursalService.usuarioDe(jwt)));
    }

    @Operation(
            summary = "Listar compras",
            description = "Filtra por proveedor (?proveedorId), rango de fechas inclusivo (?desde, ?hasta) y texto (?q: documento o proveedor)"
    )
    @GetMapping
    public ResponseEntity<List<CompraResponse>> listar(
            @RequestParam(required = false) Integer proveedorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String q
    ) {

        return ResponseEntity.ok(compraService.listar(proveedorId, desde, hasta, q));
    }

    @Operation(
            summary = "Últimas compras de un insumo o producto",
            description = "Con ?materiaPrimaId o ?productoId (uno solo) devuelve las últimas compras con su proveedor; ?limite (5 por defecto)"
    )
    @GetMapping("/ultimas")
    public ResponseEntity<List<CompraItemResponse>> ultimas(
            @RequestParam(required = false) Integer materiaPrimaId,
            @RequestParam(required = false) Integer productoId,
            @RequestParam(required = false) Integer limite
    ) {

        return ResponseEntity.ok(compraService.ultimas(materiaPrimaId, productoId, limite));
    }

    @Operation(summary = "Detalle de una compra")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Compra encontrada"),
            @ApiResponse(responseCode = "404", description = "Compra no encontrada")
    })
    @GetMapping("/{id}")
    public ResponseEntity<CompraResponse> buscarPorId(@PathVariable Integer id) {

        return ResponseEntity.ok(compraService.buscarPorId(id));
    }
}
