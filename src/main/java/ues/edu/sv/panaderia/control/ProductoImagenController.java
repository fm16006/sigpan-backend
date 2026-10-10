package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.service.ProductoImagenService;

/**
 * Imagenes de producto en un controlador aparte para no modificar
 * ProductoController, que ya estaba.
 */
@RestController
@RequestMapping("/productos/{id}/imagen")
@RequiredArgsConstructor
@Tag(name = "04. Imagenes de producto", description = "Subida y borrado de la foto del producto")
public class ProductoImagenController {

    private final ProductoImagenService imagenService;

    @Operation(
            summary = "Subir imagen",
            description = "Reemplaza la imagen actual. Acepta JPG, PNG o WEBP."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Imagen actualizada"),
            @ApiResponse(responseCode = "400", description = "Formato no permitido o archivo muy grande"),
            @ApiResponse(responseCode = "404", description = "El producto no existe")
    })
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductoResponse> subir(
            @PathVariable Integer id,
            @RequestPart("archivo") MultipartFile archivo
    ) {
        return ResponseEntity.ok(imagenService.subir(id, archivo));
    }

    @Operation(summary = "Eliminar imagen")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Imagen eliminada"),
            @ApiResponse(responseCode = "404", description = "El producto no existe")
    })
    @DeleteMapping
    public ResponseEntity<ProductoResponse> eliminar(@PathVariable Integer id) {
        return ResponseEntity.ok(imagenService.eliminar(id));
    }
}
