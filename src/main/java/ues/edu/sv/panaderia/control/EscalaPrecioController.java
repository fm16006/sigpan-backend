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
import ues.edu.sv.panaderia.modelo.dto.request.EscalaPrecioRequest;
import ues.edu.sv.panaderia.modelo.dto.response.EscalaPrecioResponse;
import ues.edu.sv.panaderia.service.EscalaPrecioService;

import java.util.List;

@RestController
@RequestMapping("/escalas-precio")
@RequiredArgsConstructor
@Tag(
        name = "17. Escalas de precio",
        description = "Tramos de precio por cantidad (mayoreo) de cada producto"
)
public class EscalaPrecioController {

    private final EscalaPrecioService service;

    @Operation(
            summary = "Crear tramo de precio por cantidad",
            description = "Agrega un tramo de mayoreo. Valida que no se traslape con los tramos activos del producto"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Tramo creado"),
            @ApiResponse(responseCode = "400", description = "Tramo traslapado o precio que no baja"),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado")
    })
    @PostMapping
    public ResponseEntity<EscalaPrecioResponse> crear(
            @Valid @RequestBody EscalaPrecioRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(request));
    }

    @Operation(summary = "Listar tramos", description = "Obtiene todos los tramos de precio por cantidad")
    @ApiResponse(responseCode = "200", description = "Tramos obtenidos")
    @GetMapping
    public ResponseEntity<List<EscalaPrecioResponse>> listar() {

        return ResponseEntity.ok(service.listar());
    }

    @Operation(
            summary = "Listar tramos de un producto",
            description = "Tramos del producto ordenados por cantidad minima"
    )
    @ApiResponse(responseCode = "200", description = "Tramos obtenidos")
    @GetMapping("/producto/{productoId}")
    public ResponseEntity<List<EscalaPrecioResponse>> listarPorProducto(@PathVariable Integer productoId) {

        return ResponseEntity.ok(service.listarPorProducto(productoId));
    }

    @Operation(summary = "Buscar tramo por ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tramo encontrado"),
            @ApiResponse(responseCode = "404", description = "Tramo no encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<EscalaPrecioResponse> buscarPorId(@PathVariable Integer id) {

        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @Operation(summary = "Actualizar tramo de precio por cantidad")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tramo actualizado"),
            @ApiResponse(responseCode = "400", description = "Tramo traslapado o precio que no baja"),
            @ApiResponse(responseCode = "404", description = "Tramo o producto no encontrado")
    })
    @PutMapping("/{id}")
    public ResponseEntity<EscalaPrecioResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody EscalaPrecioRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(service.actualizar(id, request));
    }

    @Operation(summary = "Eliminar tramo de precio por cantidad")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Tramo eliminado"),
            @ApiResponse(responseCode = "404", description = "Tramo no encontrado")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) throws JsonProcessingException {

        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
