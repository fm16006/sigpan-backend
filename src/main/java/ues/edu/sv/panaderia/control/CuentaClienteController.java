package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.DireccionClienteRequest;
import ues.edu.sv.panaderia.modelo.dto.request.PerfilRequest;
import ues.edu.sv.panaderia.modelo.dto.response.DireccionClienteResponse;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.service.CuentaClienteService;

import java.util.List;

/** HU-15: el cliente edita su perfil y sus direcciones. */
@RestController
@RequestMapping("/mi-cuenta")
@RequiredArgsConstructor
public class CuentaClienteController {

    private final CuentaClienteService service;

    @PutMapping("/perfil")
    public ResponseEntity<UsuarioResponse> perfil(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody PerfilRequest request)
            throws JsonProcessingException {
        return ResponseEntity.ok(service.actualizarPerfil(usuario(jwt), request));
    }

    @GetMapping("/direcciones")
    public ResponseEntity<List<DireccionClienteResponse>> direcciones(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.direcciones(usuario(jwt)));
    }

    @PostMapping("/direcciones")
    public ResponseEntity<DireccionClienteResponse> agregar(@AuthenticationPrincipal Jwt jwt,
                                                            @Valid @RequestBody DireccionClienteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.agregar(usuario(jwt), request));
    }

    @PutMapping("/direcciones/{id}")
    public ResponseEntity<DireccionClienteResponse> actualizar(@AuthenticationPrincipal Jwt jwt,
                                                               @PathVariable Integer id,
                                                               @Valid @RequestBody DireccionClienteRequest request) {
        return ResponseEntity.ok(service.actualizar(usuario(jwt), id, request));
    }

    @DeleteMapping("/direcciones/{id}")
    public ResponseEntity<Void> eliminar(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id) {
        service.eliminar(usuario(jwt), id);
        return ResponseEntity.noContent().build();
    }

    private static Integer usuario(Jwt jwt) {
        return Integer.valueOf(jwt.getSubject());
    }
}
