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
import ues.edu.sv.panaderia.modelo.dto.request.CajaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.SucursalRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResponse;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.service.SucursalService;

import java.util.List;

@RestController
@RequestMapping("/sucursales")
@RequiredArgsConstructor
@Tag(
        name = "17. Sucursales",
        description = "Sucursales de la panaderia y sus cajas registradoras"
)
public class SucursalController {

    private final SucursalService sucursalService;

    @Operation(
            summary = "Mi sucursal",
            description = "Sucursal asignada al usuario de la sesion, con sus cajas activas. La usa el punto de venta"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sucursal obtenida"),
            @ApiResponse(responseCode = "404", description = "El usuario no tiene sucursal asignada")
    })
    @GetMapping("/mi-sucursal")
    public ResponseEntity<SucursalResponse> miSucursal(@AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(sucursalService.miSucursal(Integer.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Listar sucursales", description = "Todas las sucursales con sus cajas (solo ADMINISTRADOR)")
    @ApiResponse(responseCode = "200", description = "Sucursales obtenidas")
    @GetMapping
    public ResponseEntity<List<SucursalResponse>> listar() {

        return ResponseEntity.ok(sucursalService.listar());
    }

    @Operation(summary = "Buscar sucursal por ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sucursal encontrada"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada")
    })
    @GetMapping("/{id}")
    public ResponseEntity<SucursalResponse> buscarPorId(@PathVariable Integer id) {

        return ResponseEntity.ok(sucursalService.buscarPorId(id));
    }

    @Operation(
            summary = "Crear sucursal",
            description = "Registra la sucursal y su primera caja (Caja 01)"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Sucursal creada"),
            @ApiResponse(responseCode = "409", description = "El codigo ya existe"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PostMapping
    public ResponseEntity<SucursalResponse> crear(
            @Valid @RequestBody SucursalRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED).body(sucursalService.crear(request));
    }

    @Operation(summary = "Actualizar sucursal")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sucursal actualizada"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada"),
            @ApiResponse(responseCode = "409", description = "Codigo repetido o desactivacion no permitida"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PutMapping("/{id}")
    public ResponseEntity<SucursalResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody SucursalRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(sucursalService.actualizar(id, request));
    }

    @Operation(
            summary = "Desactivar sucursal",
            description = "No se puede desactivar la unica sucursal activa ni una con usuarios activos asignados"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Sucursal desactivada"),
            @ApiResponse(responseCode = "404", description = "Sucursal no encontrada"),
            @ApiResponse(responseCode = "409", description = "Desactivacion no permitida")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Integer id) throws JsonProcessingException {

        sucursalService.desactivar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Usuarios de la sucursal", description = "Personal asignado a la sucursal")
    @ApiResponse(responseCode = "200", description = "Usuarios obtenidos")
    @GetMapping("/{id}/usuarios")
    public ResponseEntity<List<UsuarioResponse>> usuarios(@PathVariable Integer id) {

        return ResponseEntity.ok(sucursalService.usuarios(id));
    }

    @Operation(summary = "Listar cajas de la sucursal")
    @ApiResponse(responseCode = "200", description = "Cajas obtenidas")
    @GetMapping("/{id}/cajas")
    public ResponseEntity<List<CajaResponse>> listarCajas(@PathVariable Integer id) {

        return ResponseEntity.ok(sucursalService.listarCajas(id));
    }

    @Operation(summary = "Crear caja", description = "Nombre y codigo son unicos dentro de la sucursal")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Caja creada"),
            @ApiResponse(responseCode = "409", description = "Nombre o codigo repetido en la sucursal"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PostMapping("/{id}/cajas")
    public ResponseEntity<CajaResponse> crearCaja(
            @PathVariable Integer id,
            @Valid @RequestBody CajaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED).body(sucursalService.crearCaja(id, request));
    }

    @Operation(summary = "Actualizar caja")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Caja actualizada"),
            @ApiResponse(responseCode = "404", description = "Caja no encontrada"),
            @ApiResponse(responseCode = "409", description = "Nombre o codigo repetido, o ultima caja activa"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PutMapping("/{id}/cajas/{cajaId}")
    public ResponseEntity<CajaResponse> actualizarCaja(
            @PathVariable Integer id,
            @PathVariable Integer cajaId,
            @Valid @RequestBody CajaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(sucursalService.actualizarCaja(id, cajaId, request));
    }

    @Operation(
            summary = "Desactivar caja",
            description = "La sucursal debe conservar al menos una caja activa"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Caja desactivada"),
            @ApiResponse(responseCode = "404", description = "Caja no encontrada"),
            @ApiResponse(responseCode = "409", description = "Es la ultima caja activa")
    })
    @DeleteMapping("/{id}/cajas/{cajaId}")
    public ResponseEntity<Void> desactivarCaja(
            @PathVariable Integer id,
            @PathVariable Integer cajaId
    ) throws JsonProcessingException {

        sucursalService.desactivarCaja(id, cajaId);
        return ResponseEntity.noContent().build();
    }
}
