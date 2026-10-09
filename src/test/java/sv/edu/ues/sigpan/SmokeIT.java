package sv.edu.ues.sigpan;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Arranca el contexto completo contra un PostgreSQL 17 real (Testcontainers), deja que
 * Flyway aplique las migraciones desde una base vacía y ejerce la seguridad mínima del
 * andamiaje: salud pública y lista blanca de CORS. Además genera el esquema OpenAPI que
 * el paso de CI compara contra el versionado en {@code openapi/openapi.json}.
 */
@Testcontainers
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SmokeIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void propiedadesDinamicas(DynamicPropertyRegistry registro) {
        registro.add("sigpan.cors.origenes-permitidos", () -> "http://localhost:5173");
    }

    @Autowired
    private TestRestTemplate cliente;

    @Test
    void elContextoArrancaLasMigracionesAplicanYLaSaludResponde200() {
        ResponseEntity<String> respuesta = cliente.getForEntity("/actuator/health", String.class);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(respuesta.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    void unOrigenDeLaListaBlancaSiRecibeCabecerasDeCredenciales() {
        HttpHeaders cabecerasDePreflight = new HttpHeaders();
        cabecerasDePreflight.set(HttpHeaders.ORIGIN, "http://localhost:5173");
        cabecerasDePreflight.set("Access-Control-Request-Method", "GET");

        ResponseEntity<Void> respuesta = cliente.exchange(
                "/actuator/health",
                HttpMethod.OPTIONS,
                new HttpEntity<>(cabecerasDePreflight),
                Void.class);

        assertThat(respuesta.getHeaders().getAccessControlAllowOrigin()).isEqualTo("http://localhost:5173");
        assertThat(respuesta.getHeaders().getAccessControlAllowCredentials()).isTrue();
    }

    @Test
    void unOrigenFueraDeLaListaBlancaNoRecibeCabecerasDeCredenciales() {
        HttpHeaders cabecerasDePreflight = new HttpHeaders();
        cabecerasDePreflight.set(HttpHeaders.ORIGIN, "https://sitio-no-autorizado.example");
        cabecerasDePreflight.set("Access-Control-Request-Method", "GET");

        ResponseEntity<Void> respuesta = cliente.exchange(
                "/actuator/health",
                HttpMethod.OPTIONS,
                new HttpEntity<>(cabecerasDePreflight),
                Void.class);

        assertThat(respuesta.getHeaders().getAccessControlAllowOrigin()).isNull();
        assertThat(respuesta.getHeaders().getAccessControlAllowCredentials()).isFalse();
    }

    @Test
    void generaElEsquemaOpenApiParaLaComparacionDeCi() throws IOException {
        ResponseEntity<String> respuesta = cliente.getForEntity("/v3/api-docs", String.class);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);

        Path destino = Path.of("target", "openapi-generado.json");
        Files.writeString(destino, respuesta.getBody());
    }
}
