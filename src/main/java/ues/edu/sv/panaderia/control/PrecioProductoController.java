package ues.edu.sv.panaderia.control;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ues.edu.sv.panaderia.modelo.dto.response.PrecioProductoResponse;
import ues.edu.sv.panaderia.service.PrecioProductoService;

import java.util.List;

/** HU-06: linea de tiempo de precios de un producto. */
@RestController
@RequestMapping("/productos")
@RequiredArgsConstructor
public class PrecioProductoController {

    private final PrecioProductoService service;

    @GetMapping("/{id}/precios")
    public ResponseEntity<List<PrecioProductoResponse>> historial(@PathVariable Integer id) {
        return ResponseEntity.ok(service.historial(id));
    }
}
