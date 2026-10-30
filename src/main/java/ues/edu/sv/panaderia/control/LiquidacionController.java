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
import ues.edu.sv.panaderia.modelo.dto.request.LiquidacionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.LiquidacionResponse;
import ues.edu.sv.panaderia.service.LiquidacionService;

import java.util.List;

@RestController
@RequestMapping("/liquidaciones")
@RequiredArgsConstructor
@Tag(name = "13b. Liquidaciones", description = "Descuento automatico por sobreproduccion (HU-28)")
public class LiquidacionController {

    private final LiquidacionService liquidacionService;

    @Operation(summary = "Listar liquidaciones", description = "Incluye si rige ahora y la existencia actual")
    @GetMapping
    public ResponseEntity<List<LiquidacionResponse>> listar() {

        return ResponseEntity.ok(liquidacionService.listar());
    }

    @Operation(summary = "Crear liquidacion", description = "Umbral de existencias, horario (hasta el cierre) y porcentaje")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Liquidacion creada"),
            @ApiResponse(responseCode = "409", description = "El producto ya tiene una activa")
    })
    @PostMapping
    public ResponseEntity<LiquidacionResponse> crear(@Valid @RequestBody LiquidacionRequest request)
            throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED).body(liquidacionService.crear(request));
    }

    @Operation(summary = "Actualizar liquidacion")
    @PutMapping("/{id}")
    public ResponseEntity<LiquidacionResponse> actualizar(@PathVariable Integer id,
                                                          @Valid @RequestBody LiquidacionRequest request)
            throws JsonProcessingException {

        return ResponseEntity.ok(liquidacionService.actualizar(id, request));
    }

    @Operation(summary = "Desactivar liquidacion")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Integer id) throws JsonProcessingException {

        liquidacionService.desactivar(id);
        return ResponseEntity.noContent().build();
    }
}
