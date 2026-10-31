package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.EstadosPedido;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.modelo.entity.Venta;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** HU-39 y HU-43: correos al cliente del pedido en linea. Un fallo no detiene el pedido y queda en bitacora. */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificadorPedidos {

    /** Estados que se avisan por correo. */
    static final Set<String> AVISADOS = Set.of(
            EstadosPedido.CONFIRMADO, EstadosPedido.LISTO, EstadosPedido.EN_RUTA,
            EstadosPedido.EN_ESPERA_RETIRO, EstadosPedido.CANCELADO);

    private final EmailService emailService;
    private final PlantillaCorreo plantilla;
    private final LogService logService;

    public void pedidoRecibido(Venta venta) {

        enviar(venta, "Recibimos tu pedido #" + venta.getId(), plantilla.pedidoRecibido(venta));
    }

    public void cambioDeEstado(Venta venta) {

        if (!AVISADOS.contains(venta.getEstado())) {
            return;
        }
        enviar(venta, "Tu pedido #" + venta.getId() + " está " + EstadosPedido.etiqueta(venta.getEstado()).toLowerCase(),
                plantilla.estadoPedido(venta));
    }

    private void enviar(Venta venta, String asunto, String html) {

        if (venta.getUsuario() == null || venta.getUsuario().getEmail() == null) {
            return;
        }
        CompletableFuture<Boolean> envio;
        try {
            envio = emailService.enviar(venta.getUsuario().getEmail(), asunto, html);
        } catch (RuntimeException ex) {
            envio = CompletableFuture.completedFuture(false);
        }
        if (envio == null) {
            return;
        }
        envio.thenAccept(enviado -> {
            if (!Boolean.TRUE.equals(enviado)) {
                registrarFallo(venta, asunto);
            }
        });
    }

    private void registrarFallo(Venta venta, String asunto) {

        try {
            logService.guardarComo(venta.getUsuario(), TipoEvento.ENVIO_CORREO.name(),
                    "no se pudo enviar el correo del pedido " + venta.getId(), asunto);
        } catch (RuntimeException ex) {
            log.warn("No se pudo registrar el fallo del correo del pedido {}: {}", venta.getId(), ex.getMessage());
        }
    }
}
