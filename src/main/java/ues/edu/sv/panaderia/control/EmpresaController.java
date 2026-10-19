package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ues.edu.sv.panaderia.modelo.dto.request.EmpresaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.EmpresaResponse;
import ues.edu.sv.panaderia.service.EmpresaService;

@RestController
@RequestMapping("/empresa")
@RequiredArgsConstructor
@Tag(name = "20. Empresa", description = "Datos legales y de contacto de la empresa (registro único)")
public class EmpresaController {

    private final EmpresaService empresaService;

    @Operation(
            summary = "Obtener datos de la empresa",
            description = "Público: la tienda en línea muestra el nombre y el contacto sin iniciar sesión, "
                    + "y son los mismos datos que ya salen impresos en cada ticket."
    )
    @ApiResponse(responseCode = "200", description = "Datos de la empresa")
    @GetMapping
    public ResponseEntity<EmpresaResponse> obtener() {
        return ResponseEntity.ok(empresaService.obtener());
    }

    @Operation(summary = "Actualizar datos de la empresa", description = "Solo ADMINISTRADOR. Queda en la bitácora.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Datos actualizados"),
            @ApiResponse(responseCode = "422", description = "NIT, NRC u otro dato con formato inválido")
    })
    @PutMapping
    public ResponseEntity<EmpresaResponse> actualizar(@Valid @RequestBody EmpresaRequest request)
            throws JsonProcessingException {
        return ResponseEntity.ok(empresaService.actualizar(request));
    }

    @Operation(summary = "Subir logo", description = "Reemplaza el logo actual. Acepta JPG, PNG o WEBP. Solo ADMINISTRADOR.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Logo actualizado"),
            @ApiResponse(responseCode = "400", description = "Formato no permitido o archivo muy grande")
    })
    @PostMapping(value = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EmpresaResponse> subirLogo(@RequestPart("archivo") MultipartFile archivo)
            throws JsonProcessingException {
        return ResponseEntity.ok(empresaService.subirLogo(archivo));
    }

    @Operation(summary = "Quitar logo", description = "Solo ADMINISTRADOR.")
    @DeleteMapping("/logo")
    public ResponseEntity<EmpresaResponse> eliminarLogo() throws JsonProcessingException {
        return ResponseEntity.ok(empresaService.eliminarLogo());
    }
}
