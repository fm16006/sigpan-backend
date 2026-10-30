package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.config.EstadosPedido;
import ues.edu.sv.panaderia.modelo.entity.Venta;

/** HU-39 y HU-43: correos al cliente del pedido en linea. Un fallo no detiene la venta. */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificadorPedidos {

    private final EmailService emailService;
    private final PlantillaCorreo plantilla;

    public void pedidoRecibido(Venta venta) {

        enviar(venta, "Recibimos tu pedido #" + venta.getId(), plantilla.pedidoRecibido(venta));
    }

    public void cambioDeEstado(Venta venta) {

        enviar(venta, "Tu pedido #" + venta.getId() + " está " + EstadosPedido.etiqueta(venta.getEstado()).toLowerCase(),
                plantilla.estadoPedido(venta));
    }

    private void enviar(Venta venta, String asunto, String html) {

        if (venta.getUsuario() == null || venta.getUsuario().getEmail() == null) {
            return;
        }
        try {
            emailService.enviar(venta.getUsuario().getEmail(), asunto, html);
        } catch (RuntimeException ex) {
            log.warn("No se pudo enviar el correo del pedido {}: {}", venta.getId(), ex.getMessage());
        }
    }
}
