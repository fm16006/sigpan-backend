package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.PromocionProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionProductoResponse;
import ues.edu.sv.panaderia.service.PromocionProductoService;

import java.util.List;

@RestController
@RequestMapping("/promociones-productos")
@RequiredArgsConstructor
@Tag(
        name = "13. Promociones - Productos",
        description = "Operaciones para administrar la relación entre promociones y productos"
)
public class PromocionProductoController {

    private final PromocionProductoService service;

    @Operation(
            summary = "Crear relación promoción-producto",
            description = "Registra un producto dentro de una promoción"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Relación promoción-producto creada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Promoción o producto no encontrado"
            )
    })
    @PostMapping
    public ResponseEntity<PromocionProductoResponse> crear(
            @RequestBody PromocionProductoRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(service.crear(request));
    }

    @Operation(
            summary = "Listar relaciones promoción-producto",
            description = "Obtiene todas las relaciones entre promociones y productos registradas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Relaciones obtenidas correctamente"
    )
    @GetMapping
    public ResponseEntity<List<PromocionProductoResponse>> listar() {

        return ResponseEntity.ok(
                service.listar()
        );
    }

    @Operation(
            summary = "Buscar relación por ID",
            description = "Obtiene una relación promoción-producto utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Relación encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Relación no encontrada"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<PromocionProductoResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                service.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Listar productos de una promoción",
            description = "Obtiene todos los productos asociados a una promoción específica"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Productos de la promoción obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Promoción no encontrada"
            )
    })
    @GetMapping("/promocion/{promocionId}")
    public ResponseEntity<List<PromocionProductoResponse>> listarPorPromocion(
            @PathVariable Integer promocionId
    ) {

        return ResponseEntity.ok(
                service.listarPorPromocion(promocionId)
        );
    }

    @Operation(
            summary = "Listar promociones de un producto",
            description = "Obtiene todas las promociones asociadas a un producto específico"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Promociones del producto obtenidas correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto no encontrado"
            )
    })
    @GetMapping("/producto/{productoId}")
    public ResponseEntity<List<PromocionProductoResponse>> listarPorProducto(
            @PathVariable Integer productoId
    ) {

        return ResponseEntity.ok(
                service.listarPorProducto(productoId)
        );
    }

    @Operation(
            summary = "Actualizar relación promoción-producto",
            description = "Actualiza los datos de una relación promoción-producto existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Relación actualizada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Relación no encontrada"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<PromocionProductoResponse> actualizar(
            @PathVariable Integer id,
            @RequestBody PromocionProductoRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                service.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar relación promoción-producto",
            description = "Elimina una relación entre una promoción y un producto utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Relación eliminada correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Relación no encontrada"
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