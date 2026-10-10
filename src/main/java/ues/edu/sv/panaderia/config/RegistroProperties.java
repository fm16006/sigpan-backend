package ues.edu.sv.panaderia.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.registro")
public class RegistroProperties {

    /**
     * Rol que recibe toda cuenta creada desde el registro publico. Es configurable
     * para no quedar atado al nombre que termine usando el equipo en la tabla roles.
     */
    private String rolPorDefecto = "CLIENTE";

    private int horasVigenciaToken = 24;
}
