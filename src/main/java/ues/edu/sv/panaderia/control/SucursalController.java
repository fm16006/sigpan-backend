package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ues.edu.sv.panaderia.modelo.dto.response.SucursalResponse;
import ues.edu.sv.panaderia.service.SucursalService;

/**
 * La panaderia opera en una sola sucursal. Solo se expone su lectura, con las cajas activas,
 * para que el punto de venta sepa en que caja cobrar.
 */
@RestController
@RequestMapping("/sucursales")
@RequiredArgsConstructor
@Tag(
        name = "17. Sucursal",
        description = "La sucursal de la panaderia y sus cajas activas"
)
public class SucursalController {

    private final SucursalService sucursalService;

    @Operation(
            summary = "Mi sucursal",
            description = "La sucursal de la panaderia con sus cajas activas. La usa el punto de venta"
    )
    @ApiResponse(responseCode = "200", description = "Sucursal obtenida")
    @GetMapping("/mi-sucursal")
    public ResponseEntity<SucursalResponse> miSucursal() {

        return ResponseEntity.ok(sucursalService.miSucursal());
    }
}
