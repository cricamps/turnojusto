package cl.turnojusto.empleados.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publica los eventos pendientes del outbox cada 10 segundos (patrón transactional outbox).
 *
 * <p>Desde el Sprint 3 los entrega al tópico {@code eventos-empleados} de Azure Service Bus, donde
 * los consume fn-notificaciones (Azure Functions). Si el envío falla, el evento sigue pendiente y se
 * reintenta en la siguiente pasada; al quinto fallo queda en estado ERROR para revisarlo.</p>
 */
@Component
@ConditionalOnProperty(name = "tj.outbox.publicar", havingValue = "true", matchIfMissing = true)
public class PublicadorOutbox {

    private static final Logger LOG = LoggerFactory.getLogger(PublicadorOutbox.class);

    private final OutboxRepository repositorio;
    private final CanalEventos canal;

    public PublicadorOutbox(OutboxRepository repositorio, CanalEventos canal) {
        this.repositorio = repositorio;
        this.canal = canal;
    }

    @Scheduled(fixedDelayString = "${tj.outbox.intervalo-ms:10000}")
    @Transactional
    public void publicarPendientes() {
        for (OutboxEvento evento : repositorio.findTop20ByEstadoOrderByCreadoEnAsc("PENDIENTE")) {
            try {
                canal.enviar(evento);
                evento.marcarPublicado();
                LOG.info("Evento {} {} publicado en {}", evento.getTipoEvento(), evento.getId(), canal.destino());
            } catch (RuntimeException e) {
                evento.registrarFallo();
                LOG.warn("No se pudo publicar el evento {} en {} (intento {}): {}", evento.getId(), canal.destino(),
                        evento.getIntentos(), e.getMessage());
            }
        }
    }
}
