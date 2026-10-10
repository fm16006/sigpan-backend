package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.RegistroRequest;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.service.RegistroService;
import ues.edu.sv.panaderia.service.VerificacionService;

import java.net.URI;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "01. Autenticacion", description = "Registro de clientes y confirmacion de correo")
public class AuthController {

    private final RegistroService registroService;
    private final VerificacionService verificacionService;

    @Value("${app.url-frontend}")
    private String urlFrontend;

    @Operation(
            summary = "Registrar cliente",
            description = "Crea la cuenta inactiva y envia el correo de confirmacion. "
                    + "El rol siempre es el de cliente; no se puede elegir."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cuenta creada, correo enviado"),
            @ApiResponse(responseCode = "409", description = "El correo ya esta registrado"),
            @ApiResponse(responseCode = "422", description = "Datos invalidos")
    })
    @PostMapping("/registro")
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody RegistroRequest request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(registroService.registrar(request));
    }

    /**
     * Destino del enlace del correo. Responde con una redireccion porque lo abre
     * el navegador del usuario, no un cliente de API.
     */
    @Operation(summary = "Confirmar correo", description = "Activa la cuenta y redirige al frontend")
    @ApiResponses({
            @ApiResponse(responseCode = "302", description = "Redireccion con el resultado"),
            @ApiResponse(responseCode = "400", description = "Enlace invalido, vencido o ya usado")
    })
    @GetMapping("/verificar")
    public ResponseEntity<Void> verificar(@RequestParam String token) {
        verificacionService.confirmar(token);

        return ResponseEntity
                .status(HttpStatus.FOUND)
                .location(URI.create(urlFrontend + "/auth/login?verificado=1"))
                .build();
    }

    @Operation(summary = "Reenviar confirmacion", description = "Genera un enlace nuevo e invalida el anterior")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Correo reenviado"),
            @ApiResponse(responseCode = "400", description = "La cuenta ya esta confirmada"),
            @ApiResponse(responseCode = "404", description = "No existe la cuenta")
    })
    @PostMapping("/reenviar")
    public ResponseEntity<Void> reenviar(@Valid @RequestBody ReenvioRequest request) {
        registroService.reenviar(request.email());
        return ResponseEntity.noContent().build();
    }

    public record ReenvioRequest(
            @NotBlank @Email(message = "Ingresa un correo valido.") String email
    ) {}
}
