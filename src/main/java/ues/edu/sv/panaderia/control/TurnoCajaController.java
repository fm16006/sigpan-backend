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
import ues.edu.sv.panaderia.modelo.dto.request.AperturaTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CambioCajeroRequest;
import ues.edu.sv.panaderia.modelo.dto.request.CierreTurnoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajeroDisponibleResponse;
import ues.edu.sv.panaderia.modelo.dto.response.EstadoCajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TurnoCajaResponse;
import ues.edu.sv.panaderia.service.TurnoCajaService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/turnos")
@RequiredArgsConstructor
@Tag(name = "16b. Turnos de caja", description = "Apertura y cierre del turno del cajero")
public class TurnoCajaController {

    private final TurnoCajaService turnoService;

    @Operation(summary = "Abrir turno", description = "Registra el fondo inicial. cajaId es opcional")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Turno abierto"),
            @ApiResponse(responseCode = "409", description = "Ya hay un turno abierto")
    })
    @PostMapping("/abrir")
    public ResponseEntity<TurnoCajaResponse> abrir(
            @Valid @RequestBody AperturaTurnoRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED).body(turnoService.abrir(request, usuarioId(jwt)));
    }

    @Operation(summary = "Turno actual", description = "Turno abierto del usuario con el efectivo esperado hasta ahora")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Turno abierto"),
            @ApiResponse(responseCode = "204", description = "Sin turno abierto")
    })
    @GetMapping("/actual")
    public ResponseEntity<TurnoCajaResponse> actual(@AuthenticationPrincipal Jwt jwt) {

        return turnoService.actual(usuarioId(jwt))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Estado de las cajas",
            description = "HU-68: cada caja activa, libre u ocupada y por quien. Los montos del turno solo para "
                    + "administracion y auditoria")
    @GetMapping("/cajas")
    public ResponseEntity<List<EstadoCajaResponse>> cajas(@AuthenticationPrincipal Jwt jwt) {

        String rol = jwt.getClaimAsString(SeguridadConfig.CLAIM_ROL);
        return ResponseEntity.ok(turnoService.estadoCajas(
                Roles.ADMINISTRADOR.equals(rol) || Roles.AUDITOR.equals(rol)));
    }

    @Operation(summary = "Cajeros disponibles",
            description = "HU-68: personal de caja activo y sin otro turno abierto, para pasarle una caja")
    @GetMapping("/cajeros")
    public ResponseEntity<List<CajeroDisponibleResponse>> cajeros() {

        return ResponseEntity.ok(turnoService.cajerosDisponibles());
    }

    @Operation(summary = "Cambiar cajero",
            description = "HU-68: pasa el turno abierto a otro cajero sin cerrarlo. El cajero solo entrega el suyo")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Turno entregado"),
            @ApiResponse(responseCode = "409", description = "El turno está cerrado o el que recibe ya tiene otro")
    })
    @PostMapping("/{id}/cambiar-cajero")
    public ResponseEntity<TurnoCajaResponse> cambiarCajero(
            @PathVariable Integer id,
            @Valid @RequestBody CambioCajeroRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity.ok(turnoService.cambiarCajero(id, request, usuarioId(jwt), esAdmin(jwt)));
    }

    @Operation(summary = "Cerrar turno", description = "Compara el efectivo contado con el esperado y guarda la diferencia")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Turno cerrado"),
            @ApiResponse(responseCode = "409", description = "El turno ya estaba cerrado")
    })
    @PostMapping("/{id}/cerrar")
    public ResponseEntity<TurnoCajaResponse> cerrar(
            @PathVariable Integer id,
            @Valid @RequestBody CierreTurnoRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) throws JsonProcessingException {

        return ResponseEntity.ok(turnoService.cerrar(id, request, usuarioId(jwt), esAdmin(jwt)));
    }

    @Operation(summary = "Turnos del dia", description = "El cajero ve solo los suyos; el administrador, todos")
    @GetMapping
    public ResponseEntity<List<TurnoCajaResponse>> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(turnoService.listar(
                fecha != null ? fecha : LocalDate.now(), usuarioId(jwt), esAdmin(jwt)));
    }

    @Operation(summary = "Buscar turno")
    @GetMapping("/{id}")
    public ResponseEntity<TurnoCajaResponse> buscar(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(turnoService.buscar(id, usuarioId(jwt), esAdmin(jwt)));
    }

    private Integer usuarioId(Jwt jwt) {
        return Integer.valueOf(jwt.getSubject());
    }

    private boolean esAdmin(Jwt jwt) {
        return Roles.ADMINISTRADOR.equals(jwt.getClaimAsString(SeguridadConfig.CLAIM_ROL));
    }
}
