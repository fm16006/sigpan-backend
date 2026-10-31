package ues.edu.sv.panaderia.service;

import com.azure.communication.email.EmailClient;
import com.azure.communication.email.models.EmailMessage;
import com.azure.communication.email.models.EmailSendResult;
import com.azure.communication.email.models.EmailSendStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.util.concurrent.CompletableFuture;
import org.springframework.lang.Nullable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import ues.edu.sv.panaderia.config.AzureEmailProperties;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    @Nullable
    private final EmailClient emailClient;
    private final AzureEmailProperties propiedades;

    /** Devuelve si el correo se envio (o no hay correo configurado). */
    @Async("correoExecutor")
    public CompletableFuture<Boolean> enviar(String destinatario, String asunto, String cuerpoHtml) {
        if (!propiedades.isHabilitado() || emailClient == null) {
            log.info("Correo no enviado (sin configurar). Destino: {} | Asunto: {}\n{}",
                    destinatario, asunto, cuerpoHtml);
            return CompletableFuture.completedFuture(true);
        }

        try {
            EmailMessage mensaje = new EmailMessage()
                    .setSenderAddress(propiedades.getRemitente())
                    .setToRecipients(destinatario)
                    .setSubject(asunto)
                    .setBodyHtml(cuerpoHtml);

            EmailSendResult resultado = emailClient.beginSend(mensaje, null)
                    .waitForCompletion()
                    .getValue();

            if (resultado.getStatus() == EmailSendStatus.SUCCEEDED) {
                log.info("Correo aceptado para entrega a {} (operacion {})",
                        destinatario, resultado.getId());
                return CompletableFuture.completedFuture(true);
            } else {
                log.error("Azure rechazo el correo a {}: estado={} error={}",
                        destinatario, resultado.getStatus(),
                        resultado.getError() != null ? resultado.getError().getMessage() : "sin detalle");
            }

        } catch (Exception ex) {
            log.error("Fallo el envio de correo a {}: {}", destinatario, ex.getMessage());
        }
        return CompletableFuture.completedFuture(false);
    }
}
