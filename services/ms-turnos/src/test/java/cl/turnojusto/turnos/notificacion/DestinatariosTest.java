package cl.turnojusto.turnos.notificacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.turnojusto.turnos.integracion.ConsultaEmpleados;
import cl.turnojusto.turnos.integracion.ConsultaEmpleados.Contacto;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DestinatariosTest {

    private final ConsultaEmpleados empleados = mock(ConsultaEmpleados.class);
    private final Destinatarios destinatarios = new Destinatarios(empleados);

    @Test
    @DisplayName("Ordena primero a las personas pedidas y luego a los coordinadores, sin repetir a nadie")
    void ordenYSinRepetidos() {
        when(empleados.contactos(any(), any())).thenReturn(List.of(
                new Contacto(9L, "Coord", "coord@demo.cl", "COORDINADOR", 1001L),
                new Contacto(2L, "Bea", "bea@demo.cl", "EMPLEADO", 1001L),
                new Contacto(1L, "Ana", "ana@demo.cl", "EMPLEADO", 1001L),
                new Contacto(8L, "Emp de otra sucursal", "x@demo.cl", "EMPLEADO", 1002L)));
        var r = destinatarios.resolver(Destinatarios.pedido().persona(1L, "SOLICITANTE").persona(2L, "REEMPLAZANTE")
                .persona(1L, "OTRO").coordinadoresDe(1001L, "COORDINADOR"));
        assertThat(r).extracting(d -> d.get("empleadoId")).containsExactly(1L, 2L, 9L);
        assertThat(r).extracting(d -> d.get("motivo")).containsExactly("SOLICITANTE", "REEMPLAZANTE", "COORDINADOR");
    }

    @Test
    @DisplayName("Si ms-empleados no responde, el evento se guarda igual sin destinatarios")
    void falloNoBloquea() {
        when(empleados.contactos(any(), any())).thenThrow(new IllegalStateException("sin token"));
        assertThat(destinatarios.resolver(Destinatarios.pedido().persona(1L, "ASIGNADO"))).isEmpty();
    }

    @Test
    @DisplayName("Un pedido vacío no consulta a ms-empleados")
    void pedidoVacio() {
        assertThat(destinatarios.resolver(Destinatarios.pedido().persona(null, "X"))).isEmpty();
        verify(empleados, never()).contactos(any(), any());
    }
}
