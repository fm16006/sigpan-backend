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
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.CajaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.CajaAdminResponse;
import ues.edu.sv.panaderia.service.CajaService;

import java.util.List;

/** Solo administracion (regla general de SeguridadConfig): agregar, renombrar, quitar y activar cajas. */
@RestController
@RequestMapping("/cajas")
@RequiredArgsConstructor
@Tag(name = "16c. Cajas", description = "Cajas de la sucursal: agregar, renombrar, quitar y volver a activar")
public class CajaController {

    private final CajaService cajaService;

    @Operation(summary = "Cajas", description = "Todas las cajas, activas o no, y quien tiene cada una abierta")
    @GetMapping
    public ResponseEntity<List<CajaAdminResponse>> listar() {

        return ResponseEntity.ok(cajaService.listar());
    }

    @Operation(summary = "Agregar caja", description = "El codigo se asigna solo (C01, C02, ...)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Caja agregada"),
            @ApiResponse(responseCode = "409", description = "Ya existe una caja con ese nombre")
    })
    @PostMapping
    public ResponseEntity<CajaAdminResponse> crear(@Valid @RequestBody CajaRequest request)
            throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED).body(cajaService.crear(request));
    }

    @Operation(summary = "Renombrar caja")
    @PutMapping("/{id}")
    public ResponseEntity<CajaAdminResponse> renombrar(@PathVariable Integer id, @Valid @RequestBody CajaRequest request)
            throws JsonProcessingException {

        return ResponseEntity.ok(cajaService.renombrar(id, request));
    }

    @Operation(summary = "Quitar caja",
            description = "La desactiva: deja de aparecer en el punto de venta y conserva sus ventas y cortes")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Caja quitada"),
            @ApiResponse(responseCode = "409", description = "Tiene un turno abierto o es la unica activa")
    })
    @PatchMapping("/{id}/desactivar")
    public ResponseEntity<CajaAdminResponse> desactivar(@PathVariable Integer id) throws JsonProcessingException {

        return ResponseEntity.ok(cajaService.desactivar(id));
    }

    @Operation(summary = "Activar caja")
    @PatchMapping("/{id}/activar")
    public ResponseEntity<CajaAdminResponse> activar(@PathVariable Integer id) throws JsonProcessingException {

        return ResponseEntity.ok(cajaService.activar(id));
    }
}
