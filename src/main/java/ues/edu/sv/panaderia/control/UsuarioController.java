package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.modelo.dto.request.LoginGoogleRequest;
import ues.edu.sv.panaderia.modelo.dto.request.LoginRequest;
import ues.edu.sv.panaderia.modelo.dto.request.ReenvioVerificacionRequest;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioCreateRequest;
import ues.edu.sv.panaderia.modelo.dto.request.UsuarioUpdateRequest;
import ues.edu.sv.panaderia.modelo.dto.response.SesionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.service.SesionService;
import ues.edu.sv.panaderia.service.UsuarioService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
@Tag(
        name = "02. Usuarios",
        description = "Operaciones relacionadas con los usuarios del sistema"
)
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final SesionService sesionService;

    @Value("${app.url-frontend}")
    private String urlFrontend;


    // =========================
    // CREAR USUARIO
    // =========================

    @Operation(
            summary = "Crear usuario",
            description = "Sin sesion registra un cliente inactivo y envia el correo de confirmacion. "
                    + "Con sesion de ADMIN permite elegir el rol y el usuario queda activo."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Usuario creado correctamente"
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "El correo ya esta registrado"
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Datos inválidos"
            )
    })
    @PostMapping
    public ResponseEntity<UsuarioResponse> crear(
            @Valid @RequestBody UsuarioCreateRequest request,
            Authentication autenticacion
    ) throws JsonProcessingException {

        boolean esAdmin = autenticacion != null && autenticacion.getAuthorities().stream()
                .anyMatch(rol -> rol.getAuthority().equals("ROLE_" + Roles.ADMINISTRADOR));

        UsuarioResponse response = usuarioService.crear(request, esAdmin);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // =========================
    // LISTAR USUARIOS
    // =========================

    @Operation(
            summary = "Listar usuarios",
            description = "Obtiene todos los usuarios registrados"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Usuarios obtenidos correctamente"
    )
    @GetMapping
    public ResponseEntity<List<UsuarioResponse>> listar() {

        return ResponseEntity.ok(
                usuarioService.listar()
        );
    }


    // =========================
    // BUSCAR USUARIO
    // =========================

    @Operation(
            summary = "Buscar usuario",
            description = "Obtiene un usuario mediante su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario encontrado"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Usuario no encontrado"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                usuarioService.buscarPorId(id)
        );
    }


    // =========================
    // ACTUALIZAR USUARIO
    // =========================

    @Operation(
            summary = "Actualizar usuario",
            description = "Actualiza los datos de un usuario existente"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario actualizado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Usuario no encontrado"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Datos inválidos"
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<UsuarioResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody UsuarioUpdateRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                usuarioService.actualizar(id, request)
        );
    }


    // =========================
    // ELIMINAR USUARIO
    // =========================

    @Operation(
            summary = "Eliminar usuario",
            description = "Elimina un usuario mediante su identificador"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Usuario eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Usuario no encontrado"
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        usuarioService.eliminar(id);

        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Confirmar correo",
            description = "Destino del enlace del correo. Activa la cuenta y redirige al frontend"
    )
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(
                    responseCode = "302",
                    description = "Cuenta activada, redireccion al login"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Enlace invalido, vencido o ya usado"
            )
    })
    @GetMapping("/verificar")
    public ResponseEntity<Void> verificar(
            @RequestParam String token
    ) {

        usuarioService.verificar(token);

        return ResponseEntity
                .status(HttpStatus.FOUND)
                .location(URI.create(urlFrontend + "/auth/login?verificado=1"))
                .build();
    }

    @Operation(
            summary = "Reenviar confirmacion",
            description = "Genera un enlace nuevo e invalida el anterior"
    )
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Correo reenviado"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "La cuenta ya esta confirmada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No existe la cuenta"
            )
    })
    @PostMapping("/reenviar-verificacion")
    public ResponseEntity<Void> reenviarVerificacion(
            @Valid @RequestBody ReenvioVerificacionRequest request
    ) {

        usuarioService.reenviarVerificacion(request.getEmail());

        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Iniciar sesion",
            description = "Devuelve el token de acceso y deja la cookie de renovacion"
    )
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Sesion iniciada"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Correo o contrasena incorrectos"
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "La cuenta no ha confirmado su correo"
            )
    })
    @PostMapping("/login")
    public ResponseEntity<SesionResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {

        SesionService.SesionEmitida emitida = sesionService.iniciar(request);

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, emitida.cookie().toString())
                .body(emitida.sesion());
    }

    @Operation(
            summary = "Iniciar sesion con Google",
            description = "Valida el ID token de Google Identity Services y emite la sesion. "
                    + "Si el correo no existe crea una cuenta de cliente"
    )
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sesion iniciada"),
            @ApiResponse(responseCode = "401", description = "La credencial de Google no es valida"),
            @ApiResponse(responseCode = "403", description = "La cuenta esta desactivada"),
            @ApiResponse(responseCode = "503", description = "Google no esta configurado en el servidor")
    })
    @PostMapping("/login/google")
    public ResponseEntity<SesionResponse> loginGoogle(
            @Valid @RequestBody LoginGoogleRequest request
    ) {

        SesionService.SesionEmitida emitida = sesionService.iniciarConGoogle(request.getCredencial());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, emitida.cookie().toString())
                .body(emitida.sesion());
    }

    @Operation(
            summary = "Renovar token",
            description = "Usa la cookie de renovacion para emitir un token de acceso nuevo"
    )
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Token renovado"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Sesion invalida o vencida"
            )
    })
    @PostMapping("/renovar-token")
    public ResponseEntity<SesionResponse> renovarToken(
            @CookieValue(name = SesionService.COOKIE_REFRESCO, required = false) String tokenRefresco
    ) {

        SesionService.SesionEmitida emitida = sesionService.renovar(tokenRefresco);

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, emitida.cookie().toString())
                .body(emitida.sesion());
    }

    @Operation(
            summary = "Cerrar sesion",
            description = "Revoca la cookie de renovacion"
    )
    @SecurityRequirements
    @ApiResponse(
            responseCode = "204",
            description = "Sesion cerrada"
    )
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = SesionService.COOKIE_REFRESCO, required = false) String tokenRefresco
    ) {

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, sesionService.cerrar(tokenRefresco).toString())
                .build();
    }

    @Operation(
            summary = "Perfil",
            description = "Datos del usuario de la sesion actual"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario de la sesion"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Sin sesion"
            )
    })
    @GetMapping("/perfil")
    public ResponseEntity<UsuarioResponse> perfil(
            @AuthenticationPrincipal Jwt jwt
    ) {

        return ResponseEntity.ok(
                usuarioService.perfil(Integer.valueOf(jwt.getSubject()))
        );
    }
}

