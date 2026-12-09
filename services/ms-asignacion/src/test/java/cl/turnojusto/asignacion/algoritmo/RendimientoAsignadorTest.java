package cl.turnojusto.asignacion.algoritmo;

import static org.assertj.core.api.Assertions.assertThat;

import cl.turnojusto.asignacion.algoritmo.ExpansorCalendario.Expansion;
import cl.turnojusto.asignacion.algoritmo.Persona.Rango;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * CP-12 (parte de generación): el plan pide generar el mes de un equipo de 50 personas en menos de 10 s.
 * QA tiene equipos de 5 personas, así que el volumen se prueba aquí sobre el algoritmo con datos sintéticos:
 * 50 personas, 14 turnos semanales (2 por día) de 3 a 5 personas y restricciones al azar (semilla fija).
 * El tiempo en QA agrega la lectura de datos de ms-empleados y ms-turnos y el guardado en Oracle.
 */
class RendimientoAsignadorTest {

    @Test
    @DisplayName("CP-12: el mes de un equipo de 50 personas se genera en menos de 10 s (mejor de 5 ejecuciones bajo 1 s)")
    void cincuentaPersonas() {
        List<TurnoTipo> tipos = new ArrayList<>();
        long id = 1;
        for (int dia = 1; dia <= 7; dia++) {
            tipos.add(new TurnoTipo(id++, "Mañana " + dia, dia, "08:00", "14:00", 3 + dia % 3, LocalDate.of(2026, 1, 1), null, true));
            tipos.add(new TurnoTipo(id++, "Tarde " + dia, dia, "14:00", "21:00", 3 + (dia + 1) % 3, LocalDate.of(2026, 1, 1), null, true));
        }
        Expansion exp = ExpansorCalendario.expandir(YearMonth.of(2027, 1), tipos,
                Map.of(LocalDate.of(2027, 1, 1), "Año Nuevo"));

        Random azar = new Random(20261208L);
        List<Persona> personas = new ArrayList<>();
        for (long p = 1; p <= 50; p++) {
            List<Rango> restricciones = new ArrayList<>();
            for (int k = 0; k < azar.nextInt(4); k++) {
                LocalDate desde = LocalDate.of(2027, 1, 1 + azar.nextInt(28));
                restricciones.add(new Rango(desde, desde.plusDays(azar.nextInt(3))));
            }
            personas.add(new Persona(p, LocalDate.of(2025, 1, 1), null, restricciones, azar.nextDouble() - 0.5));
        }

        AsignadorEquitativo asignador = new AsignadorEquitativo();
        long mejor = Long.MAX_VALUE;
        ResultadoAsignacion r = null;
        for (int i = 0; i < 5; i++) {
            long t0 = System.nanoTime();
            r = asignador.asignar(exp.turnos(), personas);
            mejor = Math.min(mejor, (System.nanoTime() - t0) / 1_000_000);
        }
        int cupos = exp.turnos().stream().mapToInt(TurnoFecha::personas).sum();
        System.out.printf("CP-12 generación: %d turnos, %d cupos, 50 personas, mejor tiempo %d ms%n",
                exp.turnos().size(), cupos, mejor);

        assertThat(mejor).isLessThan(1_000);
        assertThat(r.asignaciones().size() + r.excepciones().stream().mapToInt(ResultadoAsignacion.Excepcion::cupos).sum())
                .isGreaterThanOrEqualTo(cupos);
        assertThat(r.cuotas()).hasSize(50);
    }
}
