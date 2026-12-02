package cl.turnojusto.empleados.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.azure.messaging.servicebus.ServiceBusMessage;
import com.azure.messaging.servicebus.ServiceBusSenderClient;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicadorOutboxTest {

    @Mock
    OutboxRepository repositorio;
    @Mock
    CanalEventos canal;

    @Test
    void marcaComoPublicadosLosPendientes() {
        OutboxEvento e = new OutboxEvento(1000L, "EmpleadoTrasladado", 5L, "{\"empleadoId\":5}");
        when(repositorio.findTop20ByEstadoOrderByCreadoEnAsc("PENDIENTE")).thenReturn(List.of(e));
        new PublicadorOutbox(repositorio, canal).publicarPendientes();
        verify(canal).enviar(e);
        assertThat(e.getEstado()).isEqualTo("PUBLICADO");
    }

    @Test
    void siElCanalFallaElEventoSiguePendienteYSeCuentaElIntento() {
        OutboxEvento e = new OutboxEvento(1000L, "EmpleadoTrasladado", 5L, "{}");
        when(repositorio.findTop20ByEstadoOrderByCreadoEnAsc("PENDIENTE")).thenReturn(List.of(e));
        doThrow(new IllegalStateException("Service Bus no responde")).when(canal).enviar(any());
        new PublicadorOutbox(repositorio, canal).publicarPendientes();
        assertThat(e.getEstado()).isEqualTo("PENDIENTE");
        assertThat(e.getIntentos()).isEqualTo(1);
    }

    @Test
    void trasCincoFallosQuedaEnError() {
        OutboxEvento e = new OutboxEvento(1000L, "X", 1L, "{}");
        for (int i = 0; i < 5; i++) {
            e.registrarFallo();
        }
        assertThat(e.getEstado()).isEqualTo("ERROR");
        assertThat(e.getId()).hasSize(36);
    }

    @Test
    void elMensajeDeServiceBusUsaElIdDelEventoParaDetectarDuplicados() {
        ServiceBusSenderClient emisor = org.mockito.Mockito.mock(ServiceBusSenderClient.class);
        OutboxEvento e = new OutboxEvento(1000L, "EmpleadoTrasladado", 5L, "{\"empleadoId\":5}");
        CanalServiceBus sb = new CanalServiceBus(emisor, "eventos-empleados");
        sb.enviar(e);
        ArgumentCaptor<ServiceBusMessage> m = ArgumentCaptor.forClass(ServiceBusMessage.class);
        verify(emisor).sendMessage(m.capture());
        assertThat(m.getValue().getMessageId()).isEqualTo(e.getId());
        assertThat(m.getValue().getSubject()).isEqualTo("EmpleadoTrasladado");
        assertThat(m.getValue().getApplicationProperties()).containsEntry("empresaId", 1000L);
        assertThat(m.getValue().getBody().toString()).startsWith("{\"eventoId\":\"" + e.getId() + "\"")
                .endsWith(",\"datos\":{\"empleadoId\":5}}");
        assertThat(sb.destino()).isEqualTo("servicebus:eventos-empleados");
        assertThat(new CanalLog().destino()).isEqualTo("log");
    }
}
