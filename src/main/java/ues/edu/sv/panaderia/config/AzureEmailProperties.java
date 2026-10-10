package ues.edu.sv.panaderia.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "azure.email")
public class AzureEmailProperties {

    private String connectionString;

    /** Direccion verificada en el dominio de Communication Services. */
    private String remitente;

    /** En false no se envia nada y solo se registra en el log. Util sin credenciales. */
    private boolean habilitado = true;
}
