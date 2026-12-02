package cl.turnojusto.notificaciones;

import com.azure.communication.email.EmailClient;
import com.azure.communication.email.EmailClientBuilder;
import com.azure.communication.email.models.EmailAddress;
import com.azure.communication.email.models.EmailMessage;
import com.azure.communication.email.models.EmailSendResult;
import com.azure.communication.email.models.EmailSendStatus;
import com.azure.core.util.polling.PollResponse;
import com.azure.core.util.polling.SyncPoller;
import java.time.Duration;

/** Envía correos con Azure Communication Services Email (dominio administrado por Azure en el piloto). */
public class EnvioAcs implements EnvioCorreo {

    private final EmailClient cliente;
    private final String remitente;

    public EnvioAcs(String conexion, String remitente) {
        this.cliente = new EmailClientBuilder().connectionString(conexion).buildClient();
        this.remitente = remitente;
    }

    @Override
    public void enviar(Correo correo) {
        EmailMessage mensaje = new EmailMessage()
                .setSenderAddress(remitente)
                .setToRecipients(new EmailAddress(correo.para()).setDisplayName(correo.nombrePara()))
                .setSubject(correo.asunto())
                .setBodyHtml(correo.html())
                .setBodyPlainText(correo.texto());
        SyncPoller<EmailSendResult, EmailSendResult> envio = cliente.beginSend(mensaje);
        PollResponse<EmailSendResult> r = envio.waitForCompletion(Duration.ofMinutes(2));
        EmailSendResult resultado = r.getValue();
        if (resultado == null || resultado.getStatus() != EmailSendStatus.SUCCEEDED) {
            throw new IllegalStateException("Communication Services no confirmó el envío a " + correo.para() + ": "
                    + (resultado == null ? "sin respuesta" : resultado.getStatus()));
        }
    }
}
