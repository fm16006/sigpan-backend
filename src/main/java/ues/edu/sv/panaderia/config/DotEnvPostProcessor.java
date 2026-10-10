package ues.edu.sv.panaderia.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DotEnvPostProcessor implements EnvironmentPostProcessor {

    private static final String NOMBRE_FUENTE = "dotenv";
    private static final List<String> RUTAS = List.of(".env", "../.env");

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment,
                                       SpringApplication application) {

        for (String ruta : RUTAS) {
            Path archivo = Path.of(ruta);
            if (!Files.isRegularFile(archivo)) {
                continue;
            }

            Map<String, Object> valores = leer(archivo);
            if (!valores.isEmpty()) {
                environment.getPropertySources()
                        .addLast(new MapPropertySource(NOMBRE_FUENTE, valores));
            }
            return;
        }
    }

    private Map<String, Object> leer(Path archivo) {
        Map<String, Object> valores = new HashMap<>();

        try {
            for (String linea : Files.readAllLines(archivo, StandardCharsets.UTF_8)) {
                String limpia = linea.trim();

                if (limpia.isEmpty() || limpia.startsWith("#")) {
                    continue;
                }
                if (limpia.startsWith("export ")) {
                    limpia = limpia.substring(7).trim();
                }

                int igual = limpia.indexOf('=');
                if (igual <= 0) {
                    continue;
                }

                String clave = limpia.substring(0, igual).trim();
                String valor = limpia.substring(igual + 1).trim();

                if (valor.length() >= 2
                        && ((valor.startsWith("\"") && valor.endsWith("\""))
                        || (valor.startsWith("'") && valor.endsWith("'")))) {
                    valor = valor.substring(1, valor.length() - 1);
                }

                if (!valor.isEmpty()) {
                    valores.put(clave, valor);
                }
            }
        } catch (IOException ex) {
            System.err.println("No se pudo leer " + archivo + ": " + ex.getMessage());
        }

        return valores;
    }
}
