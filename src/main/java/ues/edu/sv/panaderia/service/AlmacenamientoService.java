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

/**
 * Subida y borrado de imagenes en Blob Storage.
 *
 * No sabe nada de productos: recibe la carpeta como parametro, asi que sirve
 * igual para promociones o fotos de usuario sin cambiarle nada.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlmacenamientoService {

    @Nullable
    private final BlobContainerClient contenedor;
    private final AzureStorageProperties propiedades;
    private final ValidadorImagen validador;

    /** Datos del blob recien creado. */
    public record ArchivoSubido(String nombreBlob, String url) {}

    public ArchivoSubido subirImagen(MultipartFile archivo, String carpeta) {
        // Primero lo que puede corregir el cliente, y solo despues la configuracion
        // del servidor: asi un 400 siempre significa que el archivo esta mal.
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

        // El nombre lo genera el servidor. Usar el del cliente permitiria sobrescribir
        // otros blobs o colar rutas con ../ en el nombre.
        String nombreBlob = "%s/%s.%s".formatted(carpeta, UUID.randomUUID(), tipo.extension);

        // Se sube con las cabeceras en la misma llamada: asi el Content-Type queda
        // puesto desde el inicio y no hace falta una segunda peticion.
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

    /** Silencioso si el blob ya no existe: borrar algo ausente no es un error. */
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
