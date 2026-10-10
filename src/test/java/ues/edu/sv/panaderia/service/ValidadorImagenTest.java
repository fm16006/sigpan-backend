package ues.edu.sv.panaderia.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ues.edu.sv.panaderia.excepcion.SolicitudInvalidaException;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidadorImagenTest {

    private final ValidadorImagen validador = new ValidadorImagen();

    private static byte[] conRelleno(byte[] firma) {
        byte[] datos = new byte[32];
        System.arraycopy(firma, 0, datos, 0, firma.length);
        return datos;
    }

    @Test
    @DisplayName("reconoce un JPEG por su firma")
    void reconoceJpeg() {
        byte[] jpeg = conRelleno(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
        assertEquals(ValidadorImagen.Tipo.JPEG, validador.detectar(jpeg));
    }

    @Test
    @DisplayName("reconoce un PNG por su firma")
    void reconocePng() {
        byte[] png = conRelleno(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
        assertEquals(ValidadorImagen.Tipo.PNG, validador.detectar(png));
    }

    @Test
    @DisplayName("rechaza un archivo que solo tiene extension de imagen")
    void rechazaArchivoDisfrazado() {
        byte[] php = "<?php echo 1; ?>            ".getBytes(StandardCharsets.UTF_8);
        assertThrows(SolicitudInvalidaException.class, () -> validador.detectar(php));
    }

    @Test
    @DisplayName("rechaza RIFF que no sea WEBP")
    void rechazaRiffQueNoEsWebp() {
        byte[] wav = "RIFF____WAVEfmt ".getBytes(StandardCharsets.UTF_8);
        assertThrows(SolicitudInvalidaException.class, () -> validador.detectar(wav));
    }

    @Test
    @DisplayName("rechaza archivos vacios o demasiado cortos")
    void rechazaVacio() {
        assertThrows(SolicitudInvalidaException.class, () -> validador.detectar(new byte[0]));
        assertThrows(SolicitudInvalidaException.class, () -> validador.detectar(null));
    }
}
