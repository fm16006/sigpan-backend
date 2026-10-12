package ues.edu.sv.panaderia.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ues.edu.sv.panaderia.modelo.dto.request.RolRequest;
import ues.edu.sv.panaderia.modelo.dto.response.RolResponse;
import ues.edu.sv.panaderia.service.LogService;
import ues.edu.sv.panaderia.service.RolService;

import java.util.List;

@RestController
@RequestMapping("/roles")
@RequiredArgsConstructor
@Tag(
        name = "01. Roles",
        description = "Operaciones relacionadas con los roles del sistema"
)
public class RolController {

    private final RolService rolService;


    // =========================
    // CREAR
    // =========================

    @PostMapping
    public ResponseEntity<RolResponse> crear(
            @RequestBody RolRequest request
    ) throws JsonProcessingException {

        RolResponse response = rolService.crear(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // =========================
    // LISTAR
    // =========================

    @GetMapping
    public ResponseEntity<List<RolResponse>> listar() {

        return ResponseEntity.ok(
                rolService.listar()
        );
    }


    // =========================
    // BUSCAR POR ID
    // =========================

    @GetMapping("/{id}")
    public ResponseEntity<RolResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        return ResponseEntity.ok(
                rolService.buscarPorId(id)
        );
    }


    // =========================
    // ACTUALIZAR
    // =========================

    @PutMapping("/{id}")
    public ResponseEntity<RolResponse> actualizar(
            @PathVariable Integer id,
            @RequestBody RolRequest request
    ) throws JsonProcessingException {

        return ResponseEntity.ok(
                rolService.actualizar(id, request)
        );
    }


    // =========================
    // ELIMINAR
    // =========================

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) throws JsonProcessingException {

        rolService.eliminar(id);

        return ResponseEntity
                .noContent()
                .build();
    }
}

