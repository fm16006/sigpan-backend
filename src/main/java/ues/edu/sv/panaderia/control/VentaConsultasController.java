package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.config.Roles;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.modelo.dto.request.AnulacionVentaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.SugerenciaProduccionResponse;
import ues.edu.sv.panaderia.modelo.dto.response.TableroResponse;
import ues.edu.sv.panaderia.modelo.dto.response.VentaResponse;
import ues.edu.sv.panaderia.service.AnulacionVentaService;
import ues.edu.sv.panaderia.modelo.dto.response.UsuarioResponse;
import ues.edu.sv.panaderia.service.ConsultasVentaService;
import ues.edu.sv.panaderia.service.VentaService;

import java.time.LocalDate;
import java.util.List;

/** Anulacion (HU-37), consultas del mostrador (HU-52), sugerencia de produccion (HU-44) y tablero (HU-53). */
@RestController
@RequiredArgsConstructor
public class VentaConsultasController {

    private final AnulacionVentaService anulacionService;
    private final ConsultasVentaService consultasService;
    private final VentaService ventaService;

    @PostMapping("/ventas/{id}/anular")
    public ResponseEntity<VentaResponse> anular(@PathVariable Integer id,
                                                @Valid @RequestBody AnulacionVentaRequest request,
                                                @AuthenticationPrincipal Jwt jwt) throws JsonProcessingException {
        boolean esAdmin = Roles.ADMINISTRADOR.equals(jwt.getClaimAsString(SeguridadConfig.CLAIM_ROL));
        return ResponseEntity.ok(anulacionService.anular(id, request, Integer.valueOf(jwt.getSubject()), esAdmin));
    }

    @GetMapping("/ventas/{id}/consulta")
    public ResponseEntity<VentaResponse> consultar(@PathVariable Integer id) {
        return ResponseEntity.ok(ventaService.consultar(id));
    }

    @GetMapping("/ventas/cliente")
    public ResponseEntity<List<VentaResponse>> historialCliente(@RequestParam String correo) {
        return ResponseEntity.ok(consultasService.historialCliente(correo));
    }

    @GetMapping("/ventas/cliente/buscar")
    public ResponseEntity<UsuarioResponse> buscarCliente(@RequestParam String correo) {
        return ResponseEntity.ok(consultasService.clienteActivo(correo));
    }

    @GetMapping("/ventas/sugerencia-produccion")
    public ResponseEntity<List<SugerenciaProduccionResponse>> sugerenciaProduccion(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.ok(consultasService.sugerenciaProduccion(fecha));
    }

    @GetMapping("/tablero")
    public ResponseEntity<TableroResponse> tablero() {
        return ResponseEntity.ok(consultasService.tablero());
    }
}
