package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ues.edu.sv.panaderia.modelo.dto.response.EventoResponse;
import ues.edu.sv.panaderia.modelo.dto.response.LogResponse;
import ues.edu.sv.panaderia.service.LogService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/logs")
@RequiredArgsConstructor
@Tag(
        name = "20. logs",
        description = "bitacora de operaciones realizadas."
)
public class LogController {
    private final LogService logService;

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

    public ResponseEntity<List<LogResponse>> listar(
            @RequestParam(defaultValue = "0") int init,
            @RequestParam(defaultValue = "2147483647") int page,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fechaDesde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fechaHasta
    ) {
        LocalDate hoy = LocalDate.now();

        if (fechaDesde == null) {
            fechaDesde = hoy.withDayOfMonth(1);
        }

        if (fechaHasta == null) {
            fechaHasta = hoy.withDayOfMonth(hoy.lengthOfMonth());
        }

        return ResponseEntity.ok(
                logService.obtenerTodos(init, page, fechaDesde, fechaHasta)
        );
    }

}
