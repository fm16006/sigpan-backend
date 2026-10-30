package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ues.edu.sv.panaderia.modelo.dto.response.OfertaProductoResponse;
import ues.edu.sv.panaderia.service.OfertaCatalogoService;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "09b. Ofertas del catalogo", description = "Señalizacion de ofertas por producto (HU-30)")
public class OfertaCatalogoController {

    private final OfertaCatalogoService ofertaCatalogoService;

    @Operation(summary = "Ofertas por producto",
            description = "Productos con descuento, liquidacion, combo o escala, con precio original y con descuento")
    @GetMapping("/productos/ofertas")
    public ResponseEntity<List<OfertaProductoResponse>> ofertas() {

        return ResponseEntity.ok(ofertaCatalogoService.ofertas());
    }
}
