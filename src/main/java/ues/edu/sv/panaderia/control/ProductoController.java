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
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.config.CanalVenta;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.TipoProducto;
import ues.edu.sv.panaderia.excepcion.AccesoDenegadoException;
import ues.edu.sv.panaderia.modelo.dto.request.CanalesProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ProductoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.service.InventarioSucursalService;
import ues.edu.sv.panaderia.service.ProductoService;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/productos")
@RequiredArgsConstructor
@Tag(
        name = "04. Productos",
        description = "Operaciones para administrar los productos de la panadería"
)
public class ProductoController {

    private static final Set<String> PERSONAL = Set.of(
            "ROLE_" + Roles.ADMINISTRADOR, "ROLE_" + Roles.JEFE_PRODUCCION, "ROLE_" + Roles.BODEGUERO,
            "ROLE_" + Roles.CAJERO, "ROLE_" + Roles.DESPACHADOR);

    private final ProductoService productoService;
    private final InventarioSucursalService inventarioSucursalService;

    @Operation(
            summary = "Crear producto",
            description = "Registra un nuevo producto asociado a una categoría"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Producto creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Categoría no encontrada"
            )
    })
    @PostMapping
    public ResponseEntity<ProductoResponse> crear(
            @Valid @RequestBody ProductoRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(productoService.crear(request));
    }

    @Operation(
            summary = "Listar productos",
            description = "Obtiene todos los productos registrados; con ?tipo=ELABORADO o REVENTA filtra por tipo. La existencia (disponible/agotado) es la de la tienda en línea; ?sucursalId=N usa otra sucursal y ?todas=true la suma de todas."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Productos obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<ProductoResponse>> listar(
            @RequestParam(required = false) TipoProducto tipo,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas
    ) {

        return ResponseEntity.ok(
                productoService.listar(tipo, inventarioSucursalService.alcanceCatalogo(sucursalId, todas))
        );
    }

    @Operation(
            summary = "Buscar producto por ID",
            description = "Obtiene un producto utilizando su identificador. La existencia (disponible/agotado) es la de la tienda en línea; ?sucursalId=N usa otra sucursal y ?todas=true la suma de todas."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Producto encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<ProductoResponse> buscarPorId(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas
    ) {

        return ResponseEntity.ok(
                productoService.buscarPorId(id, inventarioSucursalService.alcanceCatalogo(sucursalId, todas))
        );
    }

    @Operation(
            summary = "Listar productos por categoría",
            description = "Obtiene todos los productos pertenecientes a una categoría. La existencia (disponible/agotado) es la de la tienda en línea; ?sucursalId=N usa otra sucursal y ?todas=true la suma de todas."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Productos obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Categoría no encontrada"
            )
    })
    @GetMapping("/categoria/{categoriaId}")
    public ResponseEntity<List<ProductoResponse>> listarPorCategoria(
            @PathVariable Integer categoriaId,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas
    ) {

        return ResponseEntity.ok(
                productoService.listarPorCategoria(categoriaId, inventarioSucursalService.alcanceCatalogo(sucursalId, todas))
        );
    }

    @Operation(
            summary = "Listar productos activos",
            description = "Obtiene únicamente los productos activos. Por defecto es el catálogo público de la tienda en línea: "
                    + "no incluye los productos con la tienda deshabilitada. Con ?canal=POS devuelve los habilitados en el "
                    + "punto de venta y exige sesión de personal. La existencia (disponible/agotado) es la de la tienda en línea; "
                    + "?sucursalId=N usa otra sucursal y ?todas=true la suma de todas."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Productos activos obtenidos correctamente"
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "El canal POS es solo para el personal"
            )
    })
    @GetMapping("/activos")
    public ResponseEntity<List<ProductoResponse>> listarActivos(
            @RequestParam(required = false) TipoProducto tipo,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(defaultValue = "false") boolean todas,
            @RequestParam(defaultValue = "TIENDA") CanalVenta canal,
            Authentication autenticacion
    ) {

        if (canal == CanalVenta.POS && !esPersonal(autenticacion)) {
            throw new AccesoDenegadoException("El catálogo del punto de venta es solo para el personal.");
        }

        return ResponseEntity.ok(
                productoService.listarActivos(tipo, inventarioSucursalService.alcanceCatalogo(sucursalId, todas), canal)
        );
    }

    @Operation(
            summary = "Habilitar o deshabilitar un producto por canal de venta",
            description = "Interruptor manual del punto de venta (disponiblePos) y/o de la tienda en línea "
                    + "(disponibleTienda). Los campos omitidos no cambian; se indica al menos uno. Es independiente de "
                    + "activo y de la existencia. Queda en la bitácora con el valor anterior y el posterior."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Canales actualizados correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "No se indicó ningún canal"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto no encontrado"
            )
    })
    @PatchMapping("/{id}/canales")
    public ResponseEntity<ProductoResponse> actualizarCanales(
            @PathVariable Integer id,
            @Valid @RequestBody CanalesProductoRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(productoService.actualizarCanales(id, request));
    }

    private static boolean esPersonal(Authentication autenticacion) {

        if (autenticacion == null || !autenticacion.isAuthenticated()) {
            return false;
        }
        return autenticacion.getAuthorities().stream().anyMatch(rol -> PERSONAL.contains(rol.getAuthority()));
    }

    @Operation(
            summary = "Actualizar producto",
            description = "Actualiza los datos de un producto existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Producto actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto o categoría no encontrada"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<ProductoResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody ProductoRequest request,
            Authentication autenticacion
    ) throws JsonProcessingException {

        boolean esAdmin = autenticacion.getAuthorities().stream()
                .anyMatch(rol -> rol.getAuthority().equals("ROLE_" + Roles.ADMINISTRADOR));

        return ResponseEntity.ok(
                productoService.actualizar(id, request, esAdmin)
        );
    }

    @Operation(
            summary = "Eliminar producto",
            description = "Elimina un producto utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Producto eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Producto no encontrado"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        productoService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
