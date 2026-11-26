package cl.turnojusto.asignacion.algoritmo;

import static org.assertj.core.api.Assertions.assertThat;

import cl.turnojusto.asignacion.algoritmo.ExpansorCalendario.Expansion;
import cl.turnojusto.asignacion.algoritmo.Persona.Rango;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.Asignacion;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.Cuota;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.TipoExcepcion;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Reglas del algoritmo (F8) con los casos del plan de pruebas: CP-04, CP-06, CP-14, CP-15 y
 * el ejemplo de cuotas de la Semana 2. El contraste de 6 meses (CP-05) está en
 * {@link ContrasteHistoricoTest}.
 */
class AsignadorEquitativoTest {

    private static final TurnoTipo VIERNES = new TurnoTipo(1L, "Viernes tarde", 5, "18:00", "22:00", 2,
            LocalDate.of(2026, 1, 1), null, true);

    private final AsignadorEquitativo asignador = new AsignadorEquitativo();

    private static Persona persona(long id) {
        return new Persona(id, LocalDate.of(2025, 1, 1), null, List.of(), 0);
    }

    private static List<Persona> equipo(int n) {
        List<Persona> lista = new ArrayList<>();
        for (long i = 1; i <= n; i++) {
            lista.add(persona(i));
        }
        return lista;
    }

    private static Map<LocalDate, List<Long>> porFecha(ResultadoAsignacion r) {
        return r.asignaciones().stream().collect(Collectors.groupingBy(Asignacion::fecha,
                Collectors.mapping(Asignacion::empleadoId, Collectors.toList())));
    }

    @Test
    @DisplayName("CP-04: no hay turnos en el feriado (18-09) ni en el día especial (25-09); los otros viernes tienen 2 personas")
    void cp04FeriadosYDiaEspecial() {
        Map<LocalDate, String> feriados = Map.of(
                LocalDate.of(2026, 9, 18), "Independencia Nacional",
                LocalDate.of(2026, 9, 25), "Día especial de la sucursal");
        Expansion exp = ExpansorCalendario.expandir(YearMonth.of(2026, 9), List.of(VIERNES), feriados);

        ResultadoAsignacion r = asignador.asignar(exp.turnos(), equipo(6));

        assertThat(exp.omitidos()).extracting(ExpansorCalendario.Omitido::fecha)
                .containsExactly(LocalDate.of(2026, 9, 18), LocalDate.of(2026, 9, 25));
        Map<LocalDate, List<Long>> fechas = porFecha(r);
        assertThat(fechas.keySet()).containsExactlyInAnyOrder(LocalDate.of(2026, 9, 4), LocalDate.of(2026, 9, 11));
        assertThat(fechas.get(LocalDate.of(2026, 9, 4))).hasSize(2);
        assertThat(fechas.get(LocalDate.of(2026, 9, 11))).hasSize(2);
        assertThat(r.excepciones()).isEmpty();
    }

    @Test
    @DisplayName("Ejemplo de la Semana 2: cuotas 4,92 · 4,92 · 3,69 · 2,46 con capacidades 8, 8, 6 y 4 (T = 16)")
    void ejemploCuotasSemana2() {
        // 8 viernes seguidos (dos meses de cuatro viernes) tratados como un período
        List<TurnoFecha> turnos = new ArrayList<>();
        LocalDate d = LocalDate.of(2026, 1, 2);
        for (int i = 0; i < 8; i++) {
            turnos.add(new TurnoFecha(VIERNES, d.plusWeeks(i)));
        }
        Persona ana = persona(1);
        Persona benjamin = persona(2);
        Persona carla = new Persona(3L, LocalDate.of(2025, 1, 1), null,
                List.of(new Rango(d, d), new Rango(d.plusWeeks(1), d.plusWeeks(1))), 0); // puede 6
        Persona diego = new Persona(4L, d.plusWeeks(4), null, List.of(), 0); // ingresa al 5.º viernes: puede 4

        ResultadoAsignacion r = asignador.asignar(turnos, List.of(ana, benjamin, carla, diego));

        assertThat(r.totalTurnosPersona()).isEqualTo(16);
        assertThat(r.sumaCapacidad()).isEqualTo(26);
        assertThat(r.cuotas()).extracting(Cuota::capacidad).containsExactly(8, 8, 6, 4);
        assertThat(r.cuotas()).extracting(Cuota::cuotaEsperada).containsExactly(4.92, 4.92, 3.69, 2.46);
        assertThat(r.desviacionMaxima()).isLessThanOrEqualTo(1.0);
        assertThat(r.asignaciones()).filteredOn(a -> a.empleadoId() == 4L)
                .allMatch(a -> !a.fecha().isBefore(d.plusWeeks(4)));
    }

    @Test
    @DisplayName("CP-14: respeta 'no puede' y vacaciones; la capacidad y la cuota bajan en proporción")
    void cp14Indisponibilidad() {
        YearMonth dic = YearMonth.of(2026, 12);
        Expansion exp = ExpansorCalendario.expandir(dic, List.of(VIERNES), Map.of());
        Persona noPuede = new Persona(2L, LocalDate.of(2025, 1, 1), null, List.of(
                new Rango(LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 4)),
                new Rango(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 11))), 0);
        Persona vacaciones = new Persona(4L, LocalDate.of(2025, 1, 1), null,
                List.of(new Rango(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 30))), 0);
        List<Persona> equipo = List.of(persona(1), noPuede, persona(3), vacaciones, persona(5), persona(6));

        ResultadoAsignacion r = asignador.asignar(exp.turnos(), equipo);

        assertThat(r.asignaciones()).filteredOn(a -> a.empleadoId() == 2L).extracting(Asignacion::fecha)
                .doesNotContain(LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 11));
        assertThat(r.asignaciones()).filteredOn(a -> a.empleadoId() == 4L).extracting(Asignacion::fecha)
                .noneMatch(f -> !f.isBefore(LocalDate.of(2026, 12, 21)) && !f.isAfter(LocalDate.of(2026, 12, 30)));
        Map<Long, Cuota> cuotas = r.cuotas().stream().collect(Collectors.toMap(Cuota::empleadoId, c -> c));
        assertThat(cuotas.get(1L).capacidad()).isEqualTo(4);
        assertThat(cuotas.get(2L).capacidad()).isEqualTo(2);
        assertThat(cuotas.get(4L).capacidad()).isEqualTo(3);
        assertThat(cuotas.get(2L).cuotaEsperada()).isLessThan(cuotas.get(1L).cuotaEsperada());
        assertThat(r.desviacionMaxima()).isLessThanOrEqualTo(1.0);
    }

    @Test
    @DisplayName("CP-06: quien ingresa a mitad del período no recibe turnos antes y queda dentro de ±1 en 3 meses")
    void cp06IngresoAMitadDePeriodo() {
        LocalDate ingreso = LocalDate.of(2026, 11, 15); // día 15 del segundo mes
        List<Persona> equipo = new ArrayList<>(equipo(5));
        equipo.add(new Persona(9L, ingreso, null, List.of(), 0));
        Map<Long, Double> deficit = new java.util.HashMap<>();

        for (YearMonth mes = YearMonth.of(2026, 10); !mes.isAfter(YearMonth.of(2026, 12)); mes = mes.plusMonths(1)) {
            Expansion exp = ExpansorCalendario.expandir(mes, List.of(VIERNES), Map.of());
            List<Persona> conDeficit = equipo.stream().map(p -> new Persona(p.empleadoId(), p.ingreso(),
                    p.desactivacion(), p.restricciones(), deficit.getOrDefault(p.empleadoId(), 0.0))).toList();
            ResultadoAsignacion r = asignador.asignar(exp.turnos(), conDeficit);
            assertThat(r.asignaciones()).filteredOn(a -> a.empleadoId() == 9L)
                    .allMatch(a -> !a.fecha().isBefore(ingreso));
            r.cuotas().forEach(c -> deficit.put(c.empleadoId(), -c.desviacion()));
            assertThat(r.desviacionMaxima()).isLessThanOrEqualTo(1.0);
        }
    }

    @Test
    @DisplayName("CP-15: una persona desactivada no aparece en la propuesta del mes siguiente")
    void cp15Desactivado() {
        Persona desactivada = new Persona(3L, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 11, 26), List.of(), 0);
        Expansion exp = ExpansorCalendario.expandir(YearMonth.of(2026, 12), List.of(VIERNES), Map.of());

        ResultadoAsignacion r = asignador.asignar(exp.turnos(), List.of(persona(1), persona(2), desactivada, persona(4)));

        assertThat(r.asignaciones()).noneMatch(a -> a.empleadoId() == 3L);
        assertThat(r.cuotas()).filteredOn(c -> c.empleadoId() == 3L).extracting(Cuota::capacidad).containsExactly(0);
    }

    @Test
    @DisplayName("Si hay menos personas disponibles que las requeridas, se registra COBERTURA_INCOMPLETA con su causa")
    void coberturaIncompleta() {
        LocalDate viernes = LocalDate.of(2026, 12, 4);
        Persona solo = persona(1);
        Persona ausente = new Persona(2L, LocalDate.of(2025, 1, 1), null, List.of(new Rango(viernes, viernes)), 0);

        ResultadoAsignacion r = asignador.asignar(List.of(new TurnoFecha(VIERNES, viernes)), List.of(solo, ausente));

        assertThat(r.asignaciones()).extracting(Asignacion::empleadoId).containsExactly(1L);
        assertThat(r.excepciones()).singleElement().satisfies(e -> {
            assertThat(e.tipo()).isEqualTo(TipoExcepcion.COBERTURA_INCOMPLETA);
            assertThat(e.cupos()).isEqualTo(1);
            assertThat(e.motivo()).contains("Faltan 1 de 2");
        });
        assertThat(r.totalTurnosPersona()).isEqualTo(1);
        assertThat(r.turnosRequeridos()).isEqualTo(2);
        assertThat(r.pctExcepciones()).isEqualTo(50.0);
    }

    @Test
    @DisplayName("Rotación de parejas: en un mes con 4 personas y 4 viernes no se repite siempre la misma pareja")
    void rotacionDeParejas() {
        Expansion exp = ExpansorCalendario.expandir(YearMonth.of(2026, 12), List.of(VIERNES), Map.of());

        ResultadoAsignacion r = asignador.asignar(exp.turnos(), equipo(4));

        long parejasDistintas = porFecha(r).values().stream().map(l -> l.stream().sorted().toList()).distinct().count();
        assertThat(parejasDistintas).isEqualTo(4);
        assertThat(r.cuotas()).extracting(Cuota::asignados).containsOnly(2);
    }

    @Test
    @DisplayName("El resultado es reproducible: los mismos datos generan la misma propuesta")
    void reproducible() {
        Expansion exp = ExpansorCalendario.expandir(YearMonth.of(2027, 1), List.of(VIERNES), Map.of());
        assertThat(asignador.asignar(exp.turnos(), equipo(5)))
                .isEqualTo(asignador.asignar(exp.turnos(), equipo(5)));
    }

    @Test
    @DisplayName("Un turno tipo solo aplica en su día de la semana y dentro de su vigencia")
    void vigenciaDelTurnoTipo() {
        TurnoTipo acotado = new TurnoTipo(2L, "Sábado", 6, "09:00", "14:00", 1, LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 20), true);
        TurnoTipo inactivo = new TurnoTipo(3L, "Domingo", 7, "10:00", "15:00", 1, LocalDate.of(2026, 1, 1), null, false);

        Expansion exp = ExpansorCalendario.expandir(YearMonth.of(2026, 12), List.of(acotado, inactivo), Map.of());

        assertThat(exp.turnos()).extracting(TurnoFecha::fecha)
                .containsExactly(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 19));
    }

    @Test
    @DisplayName("Recalcular tras una edición manual cambia asignados y desviación, no la cuota")
    void recalcularTrasEdicion() {
        List<Cuota> cuotas = List.of(new Cuota(1L, 4, 2.0, 2, 0, 0), new Cuota(2L, 4, 2.0, 2, 0.5, -0.5));

        List<Cuota> nuevas = AsignadorEquitativo.recalcular(cuotas, Map.of(1L, 3, 2L, 1));

        assertThat(nuevas).extracting(Cuota::asignados).containsExactly(3, 1);
        assertThat(nuevas).extracting(Cuota::desviacion).containsExactly(1.0, -1.5);
        assertThat(nuevas).extracting(Cuota::cuotaEsperada).containsExactly(2.0, 2.0);
    }
}
