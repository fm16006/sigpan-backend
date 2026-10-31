package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.UnidadMateriaPrimaRequest;
import ues.edu.sv.panaderia.modelo.dto.response.AlertaReordenResponse;
import ues.edu.sv.panaderia.modelo.dto.response.ExistenciaInsumoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.KardexResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LoteResponse;
import ues.edu.sv.panaderia.modelo.dto.response.UnidadMateriaPrimaResponse;
import ues.edu.sv.panaderia.service.InventarioInsumosService;

import java.time.LocalDate;
import java.util.List;

/** Kardex, reorden, lotes por vencer y unidades alternas de los insumos. */
@RestController
@RequestMapping("/materias-primas")
@RequiredArgsConstructor
public class InventarioInsumosController {

    private final InventarioInsumosService service;

    @GetMapping("/{id}/kardex")
    public ResponseEntity<KardexResponse> kardex(
            @PathVariable Integer id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok(service.kardex(id, desde, hasta));
    }

    @GetMapping("/alertas-reorden")
    public ResponseEntity<List<AlertaReordenResponse>> alertasReorden() {
        return ResponseEntity.ok(service.alertasReorden());
    }

    @GetMapping("/por-vencer")
    public ResponseEntity<List<LoteResponse>> porVencer(@RequestParam(required = false) Integer dias) {
        return ResponseEntity.ok(service.porVencer(dias));
    }

    @GetMapping("/{id}/existencia")
    public ResponseEntity<ExistenciaInsumoResponse> existencia(@PathVariable Integer id) {
        return ResponseEntity.ok(service.existencia(id));
    }

    /** HU-52: existencias por nombre, sin tildes. */
    @GetMapping("/existencias")
    public ResponseEntity<List<ExistenciaInsumoResponse>> existencias(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(service.buscarExistencias(q));
    }

    @GetMapping("/{id}/unidades")
    public ResponseEntity<List<UnidadMateriaPrimaResponse>> unidades(@PathVariable Integer id) {
        return ResponseEntity.ok(service.unidades(id));
    }

    @PostMapping("/{id}/unidades")
    public ResponseEntity<UnidadMateriaPrimaResponse> agregarUnidad(
            @PathVariable Integer id, @Valid @RequestBody UnidadMateriaPrimaRequest request)
            throws JsonProcessingException {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.agregarUnidad(id, request));
    }

    @DeleteMapping("/{id}/unidades/{unidadId}")
    public ResponseEntity<Void> quitarUnidad(@PathVariable Integer id, @PathVariable Integer unidadId) {
        service.quitarUnidad(id, unidadId);
        return ResponseEntity.noContent().build();
    }
}
