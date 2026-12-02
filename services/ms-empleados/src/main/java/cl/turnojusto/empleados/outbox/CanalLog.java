package cl.turnojusto.empleados.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Canal de respaldo: registra el evento en el log del contenedor (CloudWatch en AWS). */
public class CanalLog implements CanalEventos {

    private static final Logger LOG = LoggerFactory.getLogger(CanalLog.class);

    @Override
    public void enviar(OutboxEvento evento) {
        LOG.info("Evento {} registrado (sin Service Bus): {} {}", evento.getTipoEvento(), evento.getId(),
                evento.getCarga());
    }

    @Override
    public String destino() {
        return "log";
    }
}
