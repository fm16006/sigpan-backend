package ues.edu.sv.panaderia.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import ues.edu.sv.panaderia.config.EstadosPedido;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.time.format.DateTimeFormatter;

/**
 * Armado del HTML de los correos. Separado del envio para poder agregar plantillas
 * nuevas sin tocar EmailService.
 */
@Component
public class PlantillaCorreo {

    @Value("${app.url-frontend:http://localhost:4200}")
    private String urlFrontend = "http://localhost:4200";

    /** Enlace a la pagina publica de seguimiento. */
    String enlaceSeguimiento(Venta venta) {
        return urlFrontend + "/storefront/seguimiento?numero=" + venta.getId();
    }

    private String botonSeguimiento(Venta venta) {
        return """
                <p style="margin:24px 0">
                  <a href="%s" style="background:#5a3a22;color:#fff;padding:10px 20px;border-radius:8px;text-decoration:none;display:inline-block">
                    Ver el seguimiento
                  </a>
                </p>""".formatted(enlaceSeguimiento(venta));
    }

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

    public String pedidoRecibido(Venta venta) {

        return base("""
                <h2 style="margin:0 0 16px;font-family:Georgia,serif;color:#5a3a22">Recibimos tu pedido #%d</h2>
                <p>Hola %s, gracias por tu compra.</p>
                <p><b>%s</b>%s</p>
                %s
                <p>Total: <b>$%s</b>, a pagar %s al %s.</p>
                %s
                <p style="color:#777;font-size:13px">Te avisaremos por este medio cuando se confirme, esté listo y salga a ruta.</p>
                """.formatted(venta.getId(), nombre(venta), modalidad(venta), cuando(venta), direccion(venta),
                venta.getTotal().toPlainString(), pago(venta),
                EstadosPedido.ENTREGA.equals(venta.getModalidad()) ? "recibirlo" : "retirarlo", botonSeguimiento(venta)));
    }

    public String estadoPedido(Venta venta) {

        return base("""
                <h2 style="margin:0 0 16px;font-family:Georgia,serif;color:#5a3a22">Pedido #%d: %s</h2>
                <p>Hola %s, tu pedido cambió de estado.</p>
                <p><b>%s</b>%s</p>
                %s
                """.formatted(venta.getId(), EstadosPedido.etiqueta(venta.getEstado()), nombre(venta),
                modalidad(venta), cuando(venta), botonSeguimiento(venta)));
    }

    private static String nombre(Venta venta) {
        return HtmlUtils.htmlEscape(venta.getUsuario() != null ? venta.getUsuario().getNombre() : "");
    }

    private static String modalidad(Venta venta) {
        return EstadosPedido.ENTREGA.equals(venta.getModalidad()) ? "Entrega a domicilio" : "Retiro en tienda";
    }

    private static String cuando(Venta venta) {
        return venta.getFechaProgramada() == null ? " lo antes posible"
                : " el " + venta.getFechaProgramada().format(FECHA_HORA);
    }

    private static String direccion(Venta venta) {
        return venta.getDireccionEntrega() == null ? ""
                : "<p>Dirección: " + HtmlUtils.htmlEscape(venta.getDireccionEntrega()) + "</p>";
    }

    private static String pago(Venta venta) {
        return "TARJETA".equals(venta.getMetodoPago()) ? "con tarjeta" : "en efectivo";
    }

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");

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
