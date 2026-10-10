package ues.edu.sv.panaderia.control;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Hidden
@RestController
public class InicioController {

    @GetMapping("/")
    public ResponseEntity<Map<String, Object>> inicio() {

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("nombre", "SIGPAN API");
        respuesta.put("descripcion", "API REST del Sistema Integral de Gestion de Panaderia en Linea");
        respuesta.put("estado", "en linea");
        respuesta.put("documentacion", "/swagger-ui.html");
        respuesta.put("openapi", "/v3/api-docs");
        respuesta.put("login", "POST /usuarios/login");
        respuesta.put("fecha", Instant.now());

        return ResponseEntity.ok(respuesta);
    }
}
