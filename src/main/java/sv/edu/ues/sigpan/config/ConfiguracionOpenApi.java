package sv.edu.ues.sigpan.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fija un servidor relativo en vez de dejar que springdoc infiera host y puerto de cada
 * petición: si no se fija, el esquema generado cambia de un arranque a otro (puerto
 * aleatorio en pruebas) y el paso de CI que lo compara contra el versionado sale en falso
 * positivo todo el tiempo.
 */
@Configuration
public class ConfiguracionOpenApi {

    @Bean
    OpenAPI definicionOpenApi() {
        return new OpenAPI()
                .info(new Info().title("SIGPAN API").version("v1"))
                .addServersItem(new Server().url("/"));
    }
}
