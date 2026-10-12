
package ues.edu.sv.panaderia.control;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import ues.edu.sv.panaderia.modelo.dto.request.EventoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.EventoRequestUpdate;
import ues.edu.sv.panaderia.modelo.dto.response.EventoResponse;
import ues.edu.sv.panaderia.service.EventoService;

import java.util.List;

@RestController
@RequestMapping("/eventos")
@RequiredArgsConstructor
public class EventoController {

    private final EventoService eventoService;

    @PostMapping
    public ResponseEntity<EventoResponse> crear(
            @Valid @RequestBody EventoRequest request
    ) {
        EventoResponse response = eventoService.crear(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping
    public ResponseEntity<List<EventoResponse>> listarTodos() {

        return ResponseEntity.ok(eventoService.listarTodos());
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventoResponse> obtenerPorId(
            @PathVariable Integer id
    ) {
        return ResponseEntity.ok(eventoService.obtenerPorId(id));
    }

//    @GetMapping("/usuario/{usuarioId}")
//    public ResponseEntity<List<EventoResponse>> listarPorUsuario(
//            @PathVariable Integer usuarioId
//    ) {
//        return ResponseEntity.ok(
//                eventoService.listarPorUsuario(usuarioId)
//        );
//    }

    @PutMapping("/{id}")
    public ResponseEntity<EventoResponse> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody EventoRequestUpdate request
    ) {
        return ResponseEntity.ok(
                eventoService.actualizar(id, request)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id
    ) {
        eventoService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}
