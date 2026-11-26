package cl.turnojusto.asignacion.algoritmo;

import static org.assertj.core.api.Assertions.assertThat;

import cl.turnojusto.asignacion.algoritmo.ExpansorCalendario.Expansion;
import cl.turnojusto.asignacion.algoritmo.Persona.Rango;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.Cuota;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * CP-05 · Contraste preliminar del algoritmo con seis meses de datos (Sprint 2).
 *
 * <p>Ejecuta la generación mes a mes, arrastra el déficit de cada persona al mes siguiente y
 * verifica el criterio de aceptación del plan: la desviación acumulada de cada persona respecto
 * de su cuota es de ±1 turno o menos y las excepciones no superan el 5 % de los turnos. El
 * archivo de entrada está en {@code src/test/resources/contraste}.</p>
 */
class ContrasteHistoricoTest {

    private static final TurnoTipo VIERNES = new TurnoTipo(1L, "Viernes soporte", 5, "18:00", "22:00", 2,
            LocalDate.of(2025, 1, 1), null, true);

    @Test
    @DisplayName("CP-05 (preliminar): seis meses con |d| ≤ 1 por persona y excepciones ≤ 5 %")
    void contrasteSeisMeses() throws IOException {
        Map<Long, Persona> equipo = leer("/contraste/piloto_6_meses.csv");
        AsignadorEquitativo asignador = new AsignadorEquitativo();
        Map<Long, Double> deficit = new HashMap<>();
        int requeridos = 0;
        int cuposConExcepcion = 0;
        StringBuilder informe = new StringBuilder("Mes      | T  | Σc | desv. máx | excepciones\n");

        for (YearMonth mes = YearMonth.of(2026, 6); !mes.isAfter(YearMonth.of(2026, 11)); mes = mes.plusMonths(1)) {
            Expansion exp = ExpansorCalendario.expandir(mes, List.of(VIERNES), Map.of());
            List<Persona> personas = equipo.values().stream().map(p -> new Persona(p.empleadoId(), p.ingreso(),
                    p.desactivacion(), p.restricciones(), deficit.getOrDefault(p.empleadoId(), 0.0))).toList();

            ResultadoAsignacion r = asignador.asignar(exp.turnos(), personas);

            for (Cuota c : r.cuotas()) {
                assertThat(Math.abs(c.desviacion())).as("desviación de %s en %s", c.empleadoId(), mes)
                        .isLessThanOrEqualTo(1.0);
                deficit.put(c.empleadoId(), -c.desviacion());
            }
            r.asignaciones().forEach(a -> assertThat(equipo.get(a.empleadoId()).disponibleEn(a.fecha()))
                    .as("%s no estaba disponible el %s", a.empleadoId(), a.fecha()).isTrue());
            requeridos += r.turnosRequeridos();
            cuposConExcepcion += r.excepciones().stream().mapToInt(ResultadoAsignacion.Excepcion::cupos).sum();
            informe.append("%s  | %2d | %2d | %9.2f | %d%n".formatted(mes, r.totalTurnosPersona(), r.sumaCapacidad(),
                    r.desviacionMaxima(), r.excepciones().size()));
        }

        double pct = 100.0 * cuposConExcepcion / requeridos;
        informe.append("Excepciones del semestre: %.1f %% de %d turnos-persona%n".formatted(pct, requeridos));
        System.out.println(informe);
        assertThat(pct).isLessThanOrEqualTo(5.0);
    }

    static Map<Long, Persona> leer(String recurso) throws IOException {
        Map<Long, LocalDate> ingreso = new LinkedHashMap<>();
        Map<Long, LocalDate> baja = new HashMap<>();
        Map<Long, List<Rango>> restricciones = new HashMap<>();
        try (var lector = new BufferedReader(new InputStreamReader(
                Objects.requireNonNull(ContrasteHistoricoTest.class.getResourceAsStream(recurso)),
                StandardCharsets.UTF_8))) {
            for (String linea; (linea = lector.readLine()) != null; ) {
                if (linea.isBlank() || linea.startsWith("#")) {
                    continue;
                }
                String[] c = linea.split(";", -1);
                Long id = Long.valueOf(c[1]);
                LocalDate desde = LocalDate.parse(c[2]);
                switch (c[0]) {
                    case "ingreso" -> ingreso.put(id, desde);
                    case "baja" -> baja.put(id, desde);
                    case "restriccion" -> restricciones.computeIfAbsent(id, k -> new ArrayList<>())
                            .add(new Rango(desde, LocalDate.parse(c[3])));
                    default -> throw new IllegalArgumentException("Tipo desconocido: " + c[0]);
                }
            }
        }
        Map<Long, Persona> equipo = new LinkedHashMap<>();
        ingreso.forEach((id, f) -> equipo.put(id,
                new Persona(id, f, baja.get(id), restricciones.getOrDefault(id, List.of()), 0)));
        return equipo;
    }
}
