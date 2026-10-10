package ues.edu.sv.panaderia.service;

import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import ues.edu.sv.panaderia.config.AzureStorageProperties;
import ues.edu.sv.panaderia.excepcion.ServicioNoDisponibleException;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlmacenamientoService {

    @Nullable
    private final BlobContainerClient contenedor;
    private final AzureStorageProperties propiedades;
    private final ValidadorImagen validador;

    public record ArchivoSubido(String nombreBlob, String url) {}

    public ArchivoSubido subirImagen(MultipartFile archivo, String carpeta) {
        if (archivo == null || archivo.isEmpty()) {
            throw new SolicitudInvalidaException("No se recibio ninguna imagen.");
        }
        if (archivo.getSize() > propiedades.tamanoMaximoBytes()) {
            throw new SolicitudInvalidaException(
                    "La imagen supera los " + propiedades.getTamanoMaximoMb() + " MB.");
        }

        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }

        ValidadorImagen.Tipo tipo = validador.detectar(contenido);

        if (contenedor == null) {
            throw new ServicioNoDisponibleException(
                    "El almacenamiento de imagenes no esta configurado en este entorno.");
        }

        String nombreBlob = "%s/%s.%s".formatted(carpeta, UUID.randomUUID(), tipo.extension);

        BlobClient blob = contenedor.getBlobClient(nombreBlob);
        blob.uploadWithResponse(
                new BlobParallelUploadOptions(BinaryData.fromBytes(contenido))
                        .setHeaders(new BlobHttpHeaders()
                                .setContentType(tipo.contentType)
                                .setCacheControl("public, max-age=31536000, immutable")),
                null, null);

        log.info("Imagen subida: {}", nombreBlob);
        return new ArchivoSubido(nombreBlob, blob.getBlobUrl());
    }

    public void eliminar(String nombreBlob) {
        if (contenedor == null || !StringUtils.hasText(nombreBlob)) {
            return;
        }
        try {
            contenedor.getBlobClient(nombreBlob).deleteIfExists();
        } catch (Exception ex) {
            log.warn("No se pudo eliminar el blob {}: {}", nombreBlob, ex.getMessage());
        }
    }
}
