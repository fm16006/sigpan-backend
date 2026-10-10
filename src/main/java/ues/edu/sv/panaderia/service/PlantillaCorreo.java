package ues.edu.sv.panaderia.service;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * Armado del HTML de los correos. Separado del envio para poder agregar plantillas
 * nuevas sin tocar EmailService.
 */
@Component
public class PlantillaCorreo {

    public String verificacionCuenta(String nombre, String enlace) {
        // El nombre lo escribe el usuario al registrarse, asi que se escapa antes de
        // meterlo en el HTML; si no, podria inyectar etiquetas en el correo.
        String nombreSeguro = HtmlUtils.htmlEscape(nombre);

        return base("""
                <h2 style="margin:0 0 16px;font-family:Georgia,serif;color:#5a3a22">Confirma tu cuenta</h2>
                <p>Hola %s, gracias por registrarte en Panaderia SigPan.</p>
                <p>Para terminar el registro haz clic en el boton:</p>
                <p style="margin:28px 0">
                  <a href="%s" style="background:#5a3a22;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;display:inline-block">
                    Completar registro
                  </a>
                </p>
                <p style="color:#777;font-size:13px">El enlace vence en 24 horas. Si no fuiste tu, ignora este correo.</p>
                """.formatted(nombreSeguro, enlace));
    }

    private String base(String contenido) {
        return """
                <!doctype html>
                <html lang="es">
                  <body style="margin:0;padding:24px;background:#f5f2ee;font-family:system-ui,Arial,sans-serif;color:#2b2b2b">
                    <div style="max-width:520px;margin:0 auto;background:#fff;border-radius:12px;padding:32px">
                      %s
                      <hr style="border:0;border-top:1px solid #eee;margin:28px 0">
                      <p style="color:#999;font-size:12px;margin:0">Panaderia SigPan</p>
                    </div>
                  </body>
                </html>
                """.formatted(contenido);
    }
}
