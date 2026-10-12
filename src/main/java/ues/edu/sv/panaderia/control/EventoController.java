package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import ues.edu.sv.panaderia.modelo.dto.request.EventoRequest;
import ues.edu.sv.panaderia.modelo.dto.request.EventoRequestUpdate;
import ues.edu.sv.panaderia.modelo.dto.response.EventoResponse;
import ues.edu.sv.panaderia.service.EventoService;

import java.util.List;

@RestController
@RequestMapping("/eventos")
@RequiredArgsConstructor
@Tag(
        name = "19. Eventos",
        description = "Gestión de eventos de acciones que requieren notificaciones y registros de auditoría."
)
public class EventoController {

    private final EventoService eventoService;

    @PostMapping
    @Operation(
            summary = "Crear un evento",
            description = "Registra un nuevo evento en el sistema a partir de la información proporcionada."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Evento creado correctamente",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = EventoResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Los datos enviados son inválidos",
                    content = @Content
            )
    })
    public ResponseEntity<EventoResponse> crear(
            @Valid @RequestBody EventoRequest request
    ) {
        EventoResponse response = eventoService.crear(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping
    @Operation(
            summary = "Listar todos los eventos",
            description = "Obtiene la lista de eventos registrados en el sistema."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista de eventos obtenida correctamente",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(
                                    implementation = EventoResponse.class
                            )
                    )
            )
    })
    public ResponseEntity<List<EventoResponse>> listarTodos() {
        return ResponseEntity.ok(eventoService.listarTodos());
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Obtener un evento por ID",
            description = "Busca y devuelve la información de un evento mediante su identificador."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Evento encontrado",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = EventoResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No se encontró un evento con el identificador proporcionado",
                    content = @Content
            )
    })
    public ResponseEntity<EventoResponse> obtenerPorId(
            @Parameter(
                    description = "Identificador del evento",
                    example = "1",
                    required = true
            )
            @PathVariable Integer id
    ) {
        return ResponseEntity.ok(eventoService.obtenerPorId(id));
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Actualizar un evento",
            description = "Actualiza la información de un evento existente mediante su identificador."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Evento actualizado correctamente",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = EventoResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Los datos enviados son inválidos",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No se encontró un evento con el identificador proporcionado",
                    content = @Content
            )
    })
    public ResponseEntity<EventoResponse> actualizar(
            @Parameter(
                    description = "Identificador del evento que se actualizará",
                    example = "1",
                    required = true
            )
            @PathVariable Integer id,

            @Valid @RequestBody EventoRequestUpdate request
    ) {
        return ResponseEntity.ok(
                eventoService.actualizar(id, request)
        );
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Eliminar un evento",
            description = "Elimina un evento existente mediante su identificador."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "204",
                    description = "Evento eliminado correctamente"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No se encontró un evento con el identificador proporcionado",
                    content = @Content
            )
    })
    public ResponseEntity<Void> eliminar(
            @Parameter(
                    description = "Identificador del evento que se eliminará",
                    example = "1",
                    required = true
            )
            @PathVariable Integer id
    ) {
        eventoService.eliminar(id);

        return ResponseEntity.noContent().build();
    }
}