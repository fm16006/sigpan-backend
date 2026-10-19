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
import ues.edu.sv.panaderia.modelo.dto.request.ProveedorEstadoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProveedorRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProveedorResponse;
import ues.edu.sv.panaderia.service.ProveedorService;

import java.util.List;

@RestController
@RequestMapping("/proveedores")
@RequiredArgsConstructor
@Tag(
        name = "21. Proveedores",
        description = "Catálogo de proveedores de insumos y productos de reventa"
)
public class ProveedorController {

    private final ProveedorService proveedorService;

    @Operation(summary = "Registrar proveedor", description = "Crea un proveedor del catálogo")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Proveedor creado correctamente"),
            @ApiResponse(responseCode = "409", description = "Nombre o NIT ya registrado")
    })
    @PostMapping
    public ResponseEntity<ProveedorResponse> crear(
            @Valid @RequestBody ProveedorRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.status(HttpStatus.CREATED).body(proveedorService.crear(request));
    }

    @Operation(
            summary = "Listar proveedores",
            description = "Lista el catálogo; admite filtrar por estado (?activo) y por texto (?q: nombre, contacto o NIT)"
    )
    @GetMapping
    public ResponseEntity<List<ProveedorResponse>> listar(
            @RequestParam(required = false) Boolean activo,
            @RequestParam(required = false) String q
    ) {

        return ResponseEntity.ok(proveedorService.listar(activo, q));
    }

    @Operation(summary = "Buscar proveedor por ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Proveedor encontrado"),
            @ApiResponse(responseCode = "404", description = "Proveedor no encontrado")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ProveedorResponse> buscarPorId(@PathVariable Integer id) {

        return ResponseEntity.ok(proveedorService.buscarPorId(id));
    }

    @Operation(summary = "Actualizar proveedor")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Proveedor actualizado"),
            @ApiResponse(responseCode = "404", description = "Proveedor no encontrado"),
            @ApiResponse(responseCode = "409", description = "Nombre o NIT ya registrado")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ProveedorResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody ProveedorRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(proveedorService.actualizar(id, request));
    }

    @Operation(
            summary = "Activar o desactivar proveedor",
            description = "Un proveedor inactivo conserva su historial pero no admite nuevas compras"
    )
    @PatchMapping("/{id}/activo")
    public ResponseEntity<ProveedorResponse> cambiarEstado(
            @PathVariable Integer id,
            @Valid @RequestBody ProveedorEstadoRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(proveedorService.cambiarEstado(id, request.getActivo()));
    }

    @Operation(
            summary = "Eliminar proveedor",
            description = "Si el proveedor ya tiene compras se desactiva en lugar de borrarse"
    )
    @ApiResponse(responseCode = "204", description = "Proveedor eliminado o desactivado")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) throws JsonProcessingException {

        proveedorService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
