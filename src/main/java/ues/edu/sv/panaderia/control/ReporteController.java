package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ues.edu.sv.panaderia.config.SeguridadConfig;
import ues.edu.sv.panaderia.reportes.ReporteService;
import ues.edu.sv.panaderia.reportes.ReporteService.Archivo;
import ues.edu.sv.panaderia.reportes.ReporteService.Solicitante;
import ues.edu.sv.panaderia.reportes.ReportesProperties;
import ues.edu.sv.panaderia.reportes.modelo.DefinicionReporte;
import ues.edu.sv.panaderia.reportes.modelo.PaginaReporte;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/reportes")
@RequiredArgsConstructor
@Tag(
        name = "24. Reportes",
        description = "Motor de reportes: catálogo según el rol, vista en pantalla y exportación a PDF y hoja de cálculo"
)
public class ReporteController {

    private static final String PAGINA = "page";
    private static final String TAMANO = "size";

    private final ReporteService reporteService;
    private final ReportesProperties propiedades;

    @Operation(
            summary = "Catálogo de reportes",
            description = "Lista los reportes que el rol del usuario puede generar, con su contrato completo "
                    + "(parámetros tipados y columnas) para armar el formulario"
    )
    @ApiResponse(responseCode = "200", description = "Catálogo obtenido correctamente")
    @GetMapping
    public ResponseEntity<List<DefinicionReporte>> catalogo(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(reporteService.catalogo(rol(jwt)));
    }

    @Operation(
            summary = "Ver un reporte en pantalla",
            description = "Ejecuta el reporte con los parámetros recibidos como query params (los que declara su "
                    + "contrato) y devuelve una página de filas, los totales de todo el resultado y los metadatos"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reporte generado"),
            @ApiResponse(responseCode = "400", description = "Parámetros inválidos (mensaje por campo)"),
            @ApiResponse(responseCode = "403", description = "El rol no puede generar este reporte"),
            @ApiResponse(responseCode = "404", description = "El reporte no existe")
    })
    @GetMapping("/{codigo}")
    public ResponseEntity<PaginaReporte> ver(
            @PathVariable String codigo,
            @Parameter(description = "Página (desde 0)") @RequestParam(name = PAGINA, defaultValue = "0") int pagina,
            @Parameter(description = "Filas por página") @RequestParam(name = TAMANO, required = false) Integer tamano,
            @RequestParam Map<String, String> parametros,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return ResponseEntity.ok(reporteService.pagina(
                codigo, sinPaginacion(parametros), pagina,
                tamano == null ? propiedades.getTamanoPaginaPorDefecto() : tamano,
                solicitante(jwt)));
    }

    @Operation(
            summary = "Exportar un reporte a PDF",
            description = "Mismo reporte y mismos parámetros que la vista en pantalla, en PDF carta"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Archivo PDF"),
            @ApiResponse(responseCode = "400", description = "Parámetros inválidos"),
            @ApiResponse(responseCode = "403", description = "El rol no puede generar este reporte")
    })
    @GetMapping("/{codigo}/pdf")
    public ResponseEntity<byte[]> pdf(
            @PathVariable String codigo,
            @RequestParam Map<String, String> parametros,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return descarga(reporteService.exportarPdf(codigo, sinPaginacion(parametros), solicitante(jwt)));
    }

    @Operation(
            summary = "Exportar un reporte a hoja de cálculo",
            description = "Mismo reporte y mismos parámetros que la vista en pantalla, en .xlsx "
                    + "(montos numéricos con formato, encabezado inmovilizado)"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Archivo .xlsx"),
            @ApiResponse(responseCode = "400", description = "Parámetros inválidos"),
            @ApiResponse(responseCode = "403", description = "El rol no puede generar este reporte")
    })
    @GetMapping("/{codigo}/xlsx")
    public ResponseEntity<byte[]> xlsx(
            @PathVariable String codigo,
            @RequestParam Map<String, String> parametros,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return descarga(reporteService.exportarXlsx(codigo, sinPaginacion(parametros), solicitante(jwt)));
    }

    private ResponseEntity<byte[]> descarga(Archivo archivo) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.tipoContenido()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(archivo.nombre()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentLength(archivo.contenido().length)
                .body(archivo.contenido());
    }

    private static Map<String, String> sinPaginacion(Map<String, String> crudos) {
        Map<String, String> parametros = new HashMap<>(crudos);
        parametros.remove(PAGINA);
        parametros.remove(TAMANO);
        return parametros;
    }

    private static String rol(Jwt jwt) {
        return jwt.getClaimAsString(SeguridadConfig.CLAIM_ROL);
    }

    private static Solicitante solicitante(Jwt jwt) {
        return new Solicitante(Integer.valueOf(jwt.getSubject()), rol(jwt));
    }
}
