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
import ues.edu.sv.panaderia.modelo.dto.request.PromocionRequest;
import ues.edu.sv.panaderia.modelo.dto.response.PromocionResponse;
import ues.edu.sv.panaderia.service.PromocionService;

import java.util.List;

@RestController
@RequestMapping("/promociones")
@RequiredArgsConstructor
@Tag(
        name = "12. Promociones",
        description = "Operaciones para administrar las promociones de la panadería"
)
public class PromocionController {

    private final PromocionService promocionService;

    @Operation(
            summary = "Crear promoción",
            description = "Registra una nueva promoción. El alcance (TODOS, CATEGORIAS o PRODUCTOS) se indica con alcance, "
                    + "categoriaIds y productoIds; TODOS y CATEGORIAS alcanzan también a los productos que se agreguen después"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Promoción creada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            )
    })
    @PostMapping
    public ResponseEntity<PromocionResponse> crear(
            @Valid @RequestBody PromocionRequest request
    ) throws JsonProcessingException {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(promocionService.crear(request));
    }

    @Operation(
            summary = "Listar promociones",
            description = "Obtiene todas las promociones registradas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Promociones obtenidas correctamente"
    )
    @GetMapping
    public ResponseEntity<List<PromocionResponse>> listar() {

        return ResponseEntity.ok(
                promocionService.listar()
        );
    }

    @Operation(
            summary = "Listar promociones activas",
            description = "Obtiene las promociones que se encuentran activas"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Promociones activas obtenidas correctamente"
    )
    @GetMapping("/activas")
    public ResponseEntity<List<PromocionResponse>> listarActivas() {

        return ResponseEntity.ok(
                promocionService.listarActivas()
        );
    }

    @Operation(
            summary = "Listar promociones vigentes",
            description = "Obtiene las promociones cuya fecha de vigencia incluye la fecha actual"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Promociones vigentes obtenidas correctamente"
    )
    @GetMapping("/vigentes")
    public ResponseEntity<List<PromocionResponse>> listarVigentes() {

        return ResponseEntity.ok(
                promocionService.listarVigentes()
        );
    }

    @Operation(
            summary = "Buscar promoción por ID",
            description = "Obtiene una promoción utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Promoción encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Promoción no encontrada"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<PromocionResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                promocionService.buscarPorId(id)
        );
    }

    @Operation(
            summary = "Actualizar promoción",
            description = "Actualiza los datos y el alcance de una promoción existente. Sin alcance en el cuerpo se "
                    + "conservan el alcance y los productos actuales"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Promoción actualizada correctamente"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Promoción no encontrada"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<PromocionResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody PromocionRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                promocionService.actualizar(id, request)
        );
    }

    @Operation(
            summary = "Eliminar promoción",
            description = "Elimina una promoción utilizando su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Promoción eliminada correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Promoción no encontrada"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        promocionService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
