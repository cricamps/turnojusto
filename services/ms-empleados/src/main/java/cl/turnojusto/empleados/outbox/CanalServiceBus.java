package cl.turnojusto.empleados.outbox;

import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusMessage;
import com.azure.messaging.servicebus.ServiceBusSenderClient;
import java.time.Duration;
import org.springframework.beans.factory.DisposableBean;

/**
 * Envía los eventos del outbox a un tópico de Azure Service Bus.
 *
 * <p>El identificador del mensaje es el del evento ({@code EVENTO_ID}), así un reenvío después
 * de un fallo se detecta como duplicado en el tópico y en el consumidor (consumo idempotente).
 * El asunto del mensaje es el tipo de evento y viaja como propiedad para filtrar suscripciones.</p>
 */
public class CanalServiceBus implements CanalEventos, DisposableBean {

    private final ServiceBusSenderClient emisor;
    private final String topico;

    public CanalServiceBus(String conexion, String topico) {
        this(new ServiceBusClientBuilder().connectionString(conexion).sender().topicName(topico).buildClient(),
                topico);
    }

    CanalServiceBus(ServiceBusSenderClient emisor, String topico) {
        this.emisor = emisor;
        this.topico = topico;
    }

    @Override
    public void enviar(OutboxEvento evento) {
        emisor.sendMessage(mensaje(evento));
    }

    static ServiceBusMessage mensaje(OutboxEvento evento) {
        ServiceBusMessage m = new ServiceBusMessage(sobre(evento));
        m.setMessageId(evento.getId());
        m.setSubject(evento.getTipoEvento());
        m.setContentType("application/json");
        m.setTimeToLive(Duration.ofDays(7));
        m.getApplicationProperties().put("tipoEvento", evento.getTipoEvento());
        m.getApplicationProperties().put("empresaId", evento.getEmpresaId());
        m.getApplicationProperties().put("agregadoId", evento.getAgregadoId());
        m.getApplicationProperties().put("origen", "ms-empleados");
        return m;
    }

    /**
     * Cuerpo del mensaje: un sobre con el identificador, el tipo y la empresa del evento, y su
     * carga original en {@code datos}. Así el consumidor no depende de los metadatos del broker.
     */
    static String sobre(OutboxEvento evento) {
        return "{\"eventoId\":\"" + evento.getId() + "\",\"tipoEvento\":\"" + evento.getTipoEvento()
                + "\",\"empresaId\":" + evento.getEmpresaId() + ",\"agregadoId\":" + evento.getAgregadoId()
                + ",\"origen\":\"ms-empleados\",\"datos\":" + evento.getCarga() + "}";
    }

    @Override
    public String destino() {
        return "servicebus:" + topico;
    }

    @Override
    public void destroy() {
        emisor.close();
    }
}
