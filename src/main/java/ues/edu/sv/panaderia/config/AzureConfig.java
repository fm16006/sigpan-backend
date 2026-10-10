package ues.edu.sv.panaderia.config;

import com.azure.communication.email.EmailClient;
import com.azure.communication.email.EmailClientBuilder;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.PublicAccessType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Clientes de Azure como beans. Se crean una sola vez al arrancar porque abren y
 * reutilizan conexiones; instanciarlos por peticion seria mucho mas lento.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class AzureConfig {

    private final AzureEmailProperties emailProperties;
    private final AzureStorageProperties storageProperties;

    /** Devuelve null si no hay cadena de conexion, para poder levantar la app sin credenciales. */
    @Bean
    public EmailClient emailClient() {
        if (!StringUtils.hasText(emailProperties.getConnectionString())) {
            log.warn("Sin AZURE_EMAIL_CONNECTION_STRING: los correos solo se escribiran en el log");
            return null;
        }
        return new EmailClientBuilder()
                .connectionString(emailProperties.getConnectionString())
                .buildClient();
    }

    @Bean
    public BlobContainerClient blobContainerClient() {
        if (!StringUtils.hasText(storageProperties.getConnectionString())) {
            log.warn("Sin AZURE_STORAGE_CONNECTION_STRING: la subida de imagenes quedara deshabilitada");
            return null;
        }

        BlobContainerClient contenedor = new BlobServiceClientBuilder()
                .connectionString(storageProperties.getConnectionString())
                .buildClient()
                .getBlobContainerClient(storageProperties.getContenedor());

        // Lectura publica a nivel blob: las fotos del catalogo son publicas y asi la
        // URL se puede usar directo y el navegador la cachea, sin firmar cada acceso.
        if (!contenedor.exists()) {
            contenedor.createWithResponse(null, PublicAccessType.BLOB, null, null);
            log.info("Contenedor '{}' creado", storageProperties.getContenedor());
        }

        return contenedor;
    }
}
