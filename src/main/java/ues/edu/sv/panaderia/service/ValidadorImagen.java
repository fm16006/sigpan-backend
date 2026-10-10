package ues.edu.sv.panaderia.service;

import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import java.util.Arrays;

/**
 * Comprueba que el archivo sea realmente una imagen leyendo sus primeros bytes.
 *
 * No alcanza con mirar el Content-Type ni la extension: los manda el cliente y
 * se pueden falsificar, asi que un .php renombrado a .jpg pasaria el filtro.
 */
@Component
public class ValidadorImagen {

    public enum Tipo {
        JPEG("image/jpeg", "jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
        PNG("image/png", "png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47}),
        WEBP("image/webp", "webp", new byte[]{0x52, 0x49, 0x46, 0x46});

        public final String contentType;
        public final String extension;
        private final byte[] firma;

        Tipo(String contentType, String extension, byte[] firma) {
            this.contentType = contentType;
            this.extension = extension;
            this.firma = firma;
        }
    }

    public Tipo detectar(byte[] contenido) {
        if (contenido == null || contenido.length < 12) {
            throw new SolicitudInvalidaException("El archivo esta vacio o es demasiado pequeno.");
        }

        for (Tipo tipo : Tipo.values()) {
            byte[] inicio = Arrays.copyOf(contenido, tipo.firma.length);
            if (Arrays.equals(inicio, tipo.firma)) {
                // En WEBP los bytes 8 a 11 deben decir "WEBP"; RIFF solo no basta.
                if (tipo == Tipo.WEBP && !"WEBP".equals(new String(contenido, 8, 4))) {
                    continue;
                }
                return tipo;
            }
        }

        throw new SolicitudInvalidaException("Formato no permitido. Usa JPG, PNG o WEBP.");
    }
}
