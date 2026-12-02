package cl.turnojusto.turnos.eventos;

import cl.turnojusto.turnos.calendario.LiberacionService;
import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusErrorContext;
import com.azure.messaging.servicebus.ServiceBusProcessorClient;
import com.azure.messaging.servicebus.ServiceBusReceivedMessageContext;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consume los eventos de ms-empleados (tópico {@code eventos-empleados}, suscripción
 * {@code ms-turnos}) para liberar los turnos futuros de quien se traslada o se desactiva (CP-09 y
 * CP-15). Es la única dependencia asíncrona entre microservicios: ms-empleados no conoce los
 * turnos y ms-turnos reacciona a su evento.
 */
@Component
@ConditionalOnExpression("'${tj.service-bus.conexion:}' != ''")
public class ConsumidorEventosEmpleados implements DisposableBean {

    private static final Logger LOG = LoggerFactory.getLogger(ConsumidorEventosEmpleados.class);

    private final ProcesadorEventosEmpleados procesador;
    private final ServiceBusProcessorClient cliente;

    public ConsumidorEventosEmpleados(ProcesadorEventosEmpleados procesador,
                                      @Value("${tj.service-bus.conexion}") String conexion,
                                      @Value("${tj.service-bus.topico-empleados:eventos-empleados}") String topico,
                                      @Value("${tj.service-bus.suscripcion:ms-turnos}") String suscripcion) {
        this.procesador = procesador;
        this.cliente = new ServiceBusClientBuilder().connectionString(conexion).processor()
                .topicName(topico).subscriptionName(suscripcion).maxConcurrentCalls(1)
                .processMessage(this::alRecibir).processError(this::alFallar).buildProcessorClient();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        cliente.start();
        LOG.info("Escuchando eventos de ms-empleados en Service Bus");
    }

    private void alRecibir(ServiceBusReceivedMessageContext contexto) {
        // Si lanza una excepción, el mensaje vuelve a la suscripción y Service Bus lo reintenta.
        procesador.procesar(contexto.getMessage().getBody().toString());
    }

    private void alFallar(ServiceBusErrorContext contexto) {
        LOG.warn("Error al recibir eventos de Service Bus ({}): {}", contexto.getErrorSource(),
                contexto.getException().getMessage());
    }

    @Override
    public void destroy() {
        cliente.close();
    }

    /** Interpreta el sobre del evento; separado del cliente de Service Bus para probarlo. */
    @Component
    public static class ProcesadorEventosEmpleados {

        private final LiberacionService liberacion;
        private final JsonMapper json;

        public ProcesadorEventosEmpleados(LiberacionService liberacion, JsonMapper json) {
            this.liberacion = liberacion;
            this.json = json;
        }

        /** @return turnos liberados (0 si el evento no afecta turnos) */
        public int procesar(String mensaje) {
            JsonNode sobre = json.readTree(mensaje);
            String tipo = sobre.path("tipoEvento").asString("");
            JsonNode d = sobre.path("datos");
            long empresa = sobre.path("empresaId").asLong();
            long empleado = d.path("empleadoId").asLong();
            return switch (tipo) {
                case "EmpleadoTrasladado" -> liberacion.liberar(empresa, empleado,
                        LocalDate.parse(d.path("fechaEfectiva").asString()), d.path("equipoId").asLong(),
                        "Traslado a otra sucursal o equipo");
                case "EmpleadoDesactivado" -> liberacion.liberar(empresa, empleado,
                        LocalDate.parse(d.path("fechaDesactivacion").asString()), null, "Desactivación");
                default -> 0;
            };
        }
    }
}
