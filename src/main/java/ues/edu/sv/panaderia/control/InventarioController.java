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
import ues.edu.sv.panaderia.modelo.dto.request.InventarioMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.request.InventarioProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioMateriaPrimaResponse;
import ues.edu.sv.panaderia.modelo.dto.response.InventarioProductoResponse;
import ues.edu.sv.panaderia.service.InventarioMateriaPrimaService;
import ues.edu.sv.panaderia.service.InventarioProductoService;

import java.util.List;

@RestController
@RequestMapping("/inventarios")
@RequiredArgsConstructor
@Tag(
        name = "08. Inventario de materias primas y productos",
        description = "Operaciones para administrar el inventario de materias primas y productos\n" +
                "posibles estados \n" +
                "1. ENTRADA(entrada de materia prima)\n"+
                "2. SALIDA(uso o eliminacion de materia prima)"
)
public class InventarioController {

    private final InventarioMateriaPrimaService inventarioService;
    private final InventarioProductoService inventarioProductoService;

    @Operation(
            summary = "Crear inventario de materia prima",
            description = "Crea el registro de inventario asociado a una materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Inventario creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Materia prima no encontrada"
            )
    })
    @PostMapping("/materia-prima")
    public ResponseEntity<InventarioMateriaPrimaResponse> crear(
            @RequestBody InventarioMateriaPrimaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(inventarioService.crear(request));
    }

    @Operation(
            summary = "Listar inventarios",
            description = "Obtiene todos los inventarios de materias primas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Inventarios obtenidos correctamente"
    )
    @GetMapping("/materia-prima")
    public ResponseEntity<List<InventarioMateriaPrimaResponse>> listar(
    ) {

        return ResponseEntity.ok(
                inventarioService.listar()
        );
    }

    @Operation(
            summary = "Buscar inventario por materia prima",
            description = "Obtiene el inventario asociado a una materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario o materia prima no encontrada"
            )
    })
    @GetMapping("/{materiaPrimaId}/materia-prima")
    public ResponseEntity<InventarioMateriaPrimaResponse> buscarPorMateriaPrima(
            @PathVariable Integer materiaPrimaId
    ) {

        return ResponseEntity.ok(
                inventarioService.buscarPorMateriaPrima(
                        materiaPrimaId
                )
        );
    }

    @Operation(
            summary = "Buscar inventario por ID",
            description = "Obtiene un inventario utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @GetMapping("/materia_prima/{id}")
    public ResponseEntity<InventarioMateriaPrimaResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                inventarioService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar inventario",
            description = "Actualiza los datos del inventario de una materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @PutMapping("/materia_prima/{id}")
    public ResponseEntity<InventarioMateriaPrimaResponse> actualizar(
            @PathVariable Integer id,
            @RequestBody InventarioMateriaPrimaRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                inventarioService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar inventario",
            description = "Elimina un registro de inventario"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Inventario eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @DeleteMapping("/materia_prima/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        inventarioService.eliminar(id);

        return ResponseEntity.noContent().build();
    }


    @Operation(
            summary = "Crear inventario de producto",
            description = "Crea el registro de inventario asociado a un producto"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Inventario creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "producto no encontrada"
            )
    })
    @PostMapping("/producto")
    public ResponseEntity<InventarioProductoResponse> crear(
            @RequestBody InventarioProductoRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(inventarioProductoService.crear(request));
    }

    @Operation(
            summary = "Listar inventarios",
            description = "Obtiene todos los inventarios de productos"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Inventarios obtenidos correctamente"
    )
    @GetMapping("/producto")
    public ResponseEntity<List<InventarioProductoResponse>> listarProductos(
    ) {

        return ResponseEntity.ok(
                inventarioProductoService.listar()
        );
    }

    @Operation(
            summary = "Buscar inventario por productos",
            description = "Obtiene el inventario asociado a una materia prima"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario o productos no encontrada"
            )
    })
    @GetMapping("/producto/{productoId}")
    public ResponseEntity<InventarioProductoResponse> buscarPorProducto(
            @PathVariable Integer productoId
    ) {

        return ResponseEntity.ok(
                inventarioProductoService.buscarPorProducto(
                        productoId
                )
        );
    }

    @Operation(
            summary = "Buscar inventario por ID",
            description = "Obtiene un inventario utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @GetMapping("/{id}/producto")
    public ResponseEntity<InventarioProductoResponse> buscarPorIdProducto(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                inventarioProductoService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar inventario",
            description = "Actualiza los datos del inventario de una producto"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Inventario actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @PutMapping("/producto/{id}")
    public ResponseEntity<InventarioProductoResponse> actualizarProducto(
            @PathVariable Integer id,
            @RequestBody InventarioProductoRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                inventarioProductoService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar inventario",
            description = "Elimina un registro de inventario"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Inventario eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Inventario no encontrado"
            )
    })
    @DeleteMapping("/producto/{id}")
    public ResponseEntity<Void> eliminarProducto(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        inventarioProductoService.eliminar(id);

        return ResponseEntity.noContent().build();
    }

}
