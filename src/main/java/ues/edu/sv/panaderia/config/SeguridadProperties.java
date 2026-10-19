package ues.edu.sv.panaderia.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Validated
@Component
@ConfigurationProperties(prefix = "app.seguridad")
public class SeguridadProperties {

    @NotBlank
    @Size(min = 32, message = "JWT_SECRETO debe tener al menos 32 caracteres.")
    private String jwtSecreto;

    private int minutosToken = 30;

    private int diasRefresco = 7;

    private int minutosInactividad = 30;

    private int intentosMaximos = 5;

    private int minutosBloqueo = 15;

    private List<String> origenesCors = new ArrayList<>();

    private String cookieSameSite = "None";

    private boolean cookieSegura = true;

    private String googleClientId;
}
