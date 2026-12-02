package cl.turnojusto.turnos.eventos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cl.turnojusto.turnos.calendario.LiberacionService;
import cl.turnojusto.turnos.eventos.ConsumidorEventosEmpleados.ProcesadorEventosEmpleados;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ProcesadorEventosEmpleadosTest {

    private final LiberacionService liberacion = mock(LiberacionService.class);
    private final ProcesadorEventosEmpleados procesador =
            new ProcesadorEventosEmpleados(liberacion, JsonMapper.builder().build());

    @Test
    @DisplayName("EmpleadoTrasladado libera los turnos desde la fecha efectiva y conserva los del equipo de destino")
    void traslado() {
        when(liberacion.liberar(eq(1000L), eq(50L), eq(LocalDate.of(2026, 12, 7)), eq(2003L), anyString()))
                .thenReturn(2);
        int n = procesador.procesar("""
                {"eventoId":"e1","tipoEvento":"EmpleadoTrasladado","empresaId":1000,"agregadoId":50,"origen":"ms-empleados",
                 "datos":{"empleadoId":50,"sucursalId":1002,"equipoId":2003,"fechaEfectiva":"2026-12-07"}}""");
        assertThat(n).isEqualTo(2);
    }

    @Test
    @DisplayName("EmpleadoDesactivado libera todos los turnos desde la fecha de desactivación")
    void desactivacion() {
        procesador.procesar("""
                {"eventoId":"e2","tipoEvento":"EmpleadoDesactivado","empresaId":1000,
                 "datos":{"empleadoId":51,"fechaDesactivacion":"2026-12-10"}}""");
        verify(liberacion).liberar(eq(1000L), eq(51L), eq(LocalDate.of(2026, 12, 10)), isNull(), eq("Desactivación"));
    }

    @Test
    @DisplayName("Los demás eventos de ms-empleados no tocan los turnos")
    void otros() {
        assertThat(procesador.procesar("{\"tipoEvento\":\"EmpleadoRegistrado\",\"datos\":{}}")).isZero();
        verifyNoInteractions(liberacion);
    }

    private static String anyString() {
        return org.mockito.ArgumentMatchers.anyString();
    }

}
