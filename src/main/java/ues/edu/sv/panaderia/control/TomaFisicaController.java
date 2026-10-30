package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.ConteoRequest;
import ues.edu.sv.panaderia.modelo.dto.response.TomaFisicaResponse;
import ues.edu.sv.panaderia.service.InventarioSucursalService;
import ues.edu.sv.panaderia.service.TomaFisicaService;

import java.util.List;
import java.util.Map;

/** HU-54: toma fisica de insumos. */
@RestController
@RequestMapping("/tomas-fisicas")
@RequiredArgsConstructor
public class TomaFisicaController {

    private final TomaFisicaService service;

    @PostMapping
    public ResponseEntity<TomaFisicaResponse> abrir(@RequestBody(required = false) Map<String, String> cuerpo,
                                                    @AuthenticationPrincipal Jwt jwt) throws JsonProcessingException {
        String observacion = cuerpo == null ? null : cuerpo.get("observacion");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.abrir(observacion, InventarioSucursalService.usuarioDe(jwt)));
    }

    @GetMapping
    public ResponseEntity<List<TomaFisicaResponse>> listar() {
        return ResponseEntity.ok(service.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TomaFisicaResponse> buscar(@PathVariable Integer id) {
        return ResponseEntity.ok(service.buscar(id));
    }

    @PutMapping("/{id}/conteos")
    public ResponseEntity<TomaFisicaResponse> conteos(@PathVariable Integer id,
                                                      @Valid @RequestBody List<ConteoRequest> conteos) {
        return ResponseEntity.ok(service.registrarConteos(id, conteos));
    }

    @PostMapping("/{id}/cerrar")
    public ResponseEntity<TomaFisicaResponse> cerrar(@PathVariable Integer id) throws JsonProcessingException {
        return ResponseEntity.ok(service.cerrar(id));
    }

    @PostMapping("/{id}/anular")
    public ResponseEntity<TomaFisicaResponse> anular(@PathVariable Integer id) {
        return ResponseEntity.ok(service.anular(id));
    }
}
