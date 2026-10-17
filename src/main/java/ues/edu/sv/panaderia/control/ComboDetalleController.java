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
import ues.edu.sv.panaderia.modelo.dto.request.ComboDetalleRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ComboDetalleResponse;
import ues.edu.sv.panaderia.service.ComboDetalleService;

import java.util.List;

@RestController
@RequestMapping("/combos-detalles")
@RequiredArgsConstructor
@Tag(
        name = "15. Detalles de combos",
        description = "Operaciones para administrar los productos que componen cada combo"
)
public class ComboDetalleController {

    private final ComboDetalleService service;

    @Operation(
            summary = "Agregar producto a un combo",
            description = "Asocia un producto a un combo indicando la cantidad correspondiente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Producto agregado al combo correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Combo o producto no encontrado"
            )
    })
    @PostMapping
    public ResponseEntity<ComboDetalleResponse> crear(
            @Valid @RequestBody ComboDetalleRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(service.crear(request));
    }

    @Operation(
            summary = "Listar detalles de combos",
            description = "Obtiene todos los productos asociados a los combos"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Detalles obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<ComboDetalleResponse>> listar() {

        return ResponseEntity.ok(
                service.listar()
        );
    }

    @Operation(
            summary = "Listar productos de un combo",
            description = "Obtiene todos los productos que componen un combo específico"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Productos del combo obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Combo no encontrado"
            )
    })
    @GetMapping("/combo/{comboId}")
    public ResponseEntity<List<ComboDetalleResponse>> listarPorCombo(
            @PathVariable Integer comboId
    ) {

        return ResponseEntity.ok(
                service.listarPorCombo(comboId)
        );
    }

    @Operation(
            summary = "Listar combos por producto",
            description = "Obtiene los combos que contienen un producto específico"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Combos obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto no encontrado"
            )
    })
    @GetMapping("/producto/{productoId}")
    public ResponseEntity<List<ComboDetalleResponse>> listarPorProducto(
            @PathVariable Integer productoId
    ) {

        return ResponseEntity.ok(
                service.listarPorProducto(productoId)
        );
    }

    @Operation(
            summary = "Buscar detalle por ID",
            description = "Obtiene un detalle de combo utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalle encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<ComboDetalleResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                service.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar detalle de combo",
            description = "Actualiza el producto o cantidad asociada a un combo"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Detalle actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle, combo o producto no encontrado"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<ComboDetalleResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody ComboDetalleRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                service.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar detalle de combo",
            description = "Elimina un producto de un combo"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Detalle eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Detalle no encontrado"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        service.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
