package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.TrasladoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.TrasladoResponse;
import ues.edu.sv.panaderia.service.InventarioSucursalService;
import ues.edu.sv.panaderia.service.TrasladoService;

import java.util.List;

@RestController
@RequestMapping("/traslados")
@RequiredArgsConstructor
@Tag(
        name = "23. Traslados entre sucursales",
        description = "Mueve materia prima y producto de una sucursal a otra: una salida en el origen y una entrada "
                + "en el destino con el mismo documento (TRA-000123) y el mismo costo. Es atómico y no deja "
                + "el origen en negativo."
)
public class TrasladoController {

    private final TrasladoService trasladoService;

    @Operation(
            summary = "Registrar traslado",
            description = "Crea el traslado y sus movimientos de salida (origen) y entrada (destino). "
                    + "Roles: ADMINISTRADOR y BODEGUERO."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Traslado registrado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, mismo origen y destino o existencia insuficiente en el origen"),
            @ApiResponse(responseCode = "404", description = "Sucursal, materia prima o producto no encontrado")
    })
    @PostMapping
    public ResponseEntity<TrasladoResponse> registrar(
            @Valid @RequestBody TrasladoRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(trasladoService.registrar(request, InventarioSucursalService.usuarioDe(jwt)));
    }

    @Operation(
            summary = "Listar traslados",
            description = "El más reciente primero. Con ?sucursalId filtra los que salieron de esa sucursal o llegaron a ella. "
                    + "Roles: ADMINISTRADOR, BODEGUERO y JEFE_PRODUCCION (solo lectura)."
    )
    @ApiResponse(responseCode = "200", description = "Traslados obtenidos correctamente")
    @GetMapping
    public ResponseEntity<List<TrasladoResponse>> listar(
            @RequestParam(required = false) Integer sucursalId
    ) {

        return ResponseEntity.ok(trasladoService.listar(sucursalId));
    }

    @Operation(
            summary = "Buscar traslado por ID",
            description = "Devuelve el traslado con sus líneas"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Traslado encontrado"),
            @ApiResponse(responseCode = "404", description = "Traslado no encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<TrasladoResponse> buscarPorId(@PathVariable Integer id) {

        return ResponseEntity.ok(trasladoService.buscarPorId(id));
    }
}
