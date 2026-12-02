package cl.turnojusto.empleados.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Elige el canal del outbox según la configuración del ambiente. */
@Configuration
public class ConfiguracionCanal {

    private static final Logger LOG = LoggerFactory.getLogger(ConfiguracionCanal.class);

    @Bean
    CanalEventos canalEventos(@Value("${tj.service-bus.conexion:}") String conexion,
                              @Value("${tj.service-bus.topico:eventos-empleados}") String topico) {
        if (conexion == null || conexion.isBlank()) {
            LOG.warn("tj.service-bus.conexion no está configurada: los eventos solo quedarán en el log");
            return new CanalLog();
        }
        LOG.info("Los eventos del outbox se publicarán en el tópico {} de Azure Service Bus", topico);
        return new CanalServiceBus(conexion, topico);
    }
}
