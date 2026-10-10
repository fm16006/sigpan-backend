package ues.edu.sv.panaderia.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "azure.storage")
public class AzureStorageProperties {

    private String connectionString;

    private String contenedor = "imagenes";

    private int tamanoMaximoMb = 3;

    public long tamanoMaximoBytes() {
        return (long) tamanoMaximoMb * 1024 * 1024;
    }
}
