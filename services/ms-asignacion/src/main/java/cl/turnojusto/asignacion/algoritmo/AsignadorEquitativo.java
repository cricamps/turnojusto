package cl.turnojusto.asignacion.algoritmo;

import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.Asignacion;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.Cuota;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.Excepcion;
import cl.turnojusto.asignacion.algoritmo.ResultadoAsignacion.TipoExcepcion;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Algoritmo de generación automática equitativa (F8).
 *
 * <p><b>Criterio de equidad</b> (Semana 2, ajustado con la retroalimentación de la Semana 1):
 * la equidad se mide contra una cuota proporcional a la disponibilidad de cada persona.</p>
 * <ul>
 *   <li><b>Capacidad c</b>: turnos-fecha del mes en que la persona podía ser asignada (ya
 *       ingresó a la rotación, sigue activa y no registró una restricción ese día).</li>
 *   <li><b>T</b>: turnos-persona del mes que se pueden cubrir. Si un turno pide más personas
 *       de las que hay disponibles, solo cuenta lo que se puede cubrir y el resto se registra
 *       como excepción {@code COBERTURA_INCOMPLETA}.</li>
 *   <li><b>Cuota esperada</b>: e = T × c / Σc.</li>
 *   <li><b>Meta del mes</b>: e + déficit previo (lo que se le debe de meses anteriores).</li>
 *   <li><b>Desviación acumulada</b>: d = asignados − meta. Criterio de aceptación: |d| ≤ 1.</li>
 * </ul>
 *
 * <p><b>Reglas</b>, en orden de prioridad:</p>
 * <ol>
 *   <li>Regla dura: nadie recibe un turno en una fecha en que no está disponible.</li>
 *   <li>Mayor déficit relativo: los turnos se recorren en orden cronológico y cada cupo se
 *       asigna a quien tiene más turnos pendientes respecto de las oportunidades que le quedan
 *       en el mes, (meta − asignados) / turnos disponibles restantes. Así, quien tiene pocas
 *       fechas disponibles recibe turnos en esas fechas y la desviación final queda acotada.</li>
 *   <li>Rotación de parejas (preferencia): al completar un turno de dos o más personas se
 *       penaliza levemente repetir una pareja que ya trabajó junta en el mes.</li>
 *   <li>Desempate: menor identificador, para que el resultado sea reproducible.</li>
 * </ol>
 *
 * <p>La clase no depende de Spring ni de la base de datos: recibe los datos ya consultados y
 * devuelve la propuesta, lo que permite probarla con casos borde y con datos históricos.</p>
 */
public class AsignadorEquitativo {

    /** Penalización por repetir pareja; 0,10 mantiene |d| ≤ 1 en las simulaciones del plan de pruebas. */
    public static final double PENALIZACION_PAREJA = 0.10;

    private final double penalizacionPareja;

    public AsignadorEquitativo() {
        this(PENALIZACION_PAREJA);
    }

    public AsignadorEquitativo(double penalizacionPareja) {
        this.penalizacionPareja = penalizacionPareja;
    }

    public ResultadoAsignacion asignar(List<TurnoFecha> turnos, List<Persona> personas) {
        List<Persona> equipo = personas.stream().sorted(Comparator.comparing(Persona::empleadoId)).toList();

        // 1. Capacidad de cada persona y T (turnos-persona que se pueden cubrir)
        Map<Long, Integer> capacidad = new LinkedHashMap<>();
        equipo.forEach(p -> capacidad.put(p.empleadoId(), 0));
        int requeridos = 0;
        int totalCubrible = 0;
        for (TurnoFecha t : turnos) {
            int disponibles = 0;
            for (Persona p : equipo) {
                if (p.disponibleEn(t.fecha())) {
                    capacidad.merge(p.empleadoId(), 1, Integer::sum);
                    disponibles++;
                }
            }
            requeridos += t.personas();
            totalCubrible += Math.min(t.personas(), disponibles);
        }
        int sumaC = capacidad.values().stream().mapToInt(Integer::intValue).sum();

        // 2. Cuota esperada y meta del mes
        Map<Long, Double> cuota = new HashMap<>();
        Map<Long, Double> meta = new HashMap<>();
        for (Persona p : equipo) {
            double e = sumaC == 0 ? 0 : (double) totalCubrible * capacidad.get(p.empleadoId()) / sumaC;
            cuota.put(p.empleadoId(), e);
            meta.put(p.empleadoId(), e + p.deficitPrevio());
        }

        // 3. Asignación cronológica por mayor déficit relativo
        Map<Long, Integer> asignados = new HashMap<>();
        Map<Long, Integer> restantes = new HashMap<>(capacidad);
        Map<Set<Long>, Integer> parejas = new HashMap<>();
        List<Asignacion> asignaciones = new ArrayList<>();
        List<Excepcion> excepciones = new ArrayList<>();
        equipo.forEach(p -> asignados.put(p.empleadoId(), 0));

        for (TurnoFecha t : turnos) {
            List<Long> candidatos = equipo.stream().filter(p -> p.disponibleEn(t.fecha()))
                    .map(Persona::empleadoId).toList();
            Map<Long, Double> prioridad = new HashMap<>();
            for (Long id : candidatos) {
                prioridad.put(id, (meta.get(id) - asignados.get(id)) / restantes.get(id));
            }
            List<Long> elegidos = new ArrayList<>();
            while (elegidos.size() < t.personas() && elegidos.size() < candidatos.size()) {
                Long mejor = null;
                double mejorPuntaje = Double.NEGATIVE_INFINITY;
                for (Long id : candidatos) {
                    if (elegidos.contains(id)) {
                        continue;
                    }
                    double puntaje = prioridad.get(id) - penalizacionPareja * vecesJuntos(parejas, id, elegidos);
                    if (puntaje > mejorPuntaje + 1e-12) {
                        mejor = id;
                        mejorPuntaje = puntaje;
                    }
                }
                elegidos.add(mejor);
            }
            for (int i = 0; i < elegidos.size(); i++) {
                for (int j = i + 1; j < elegidos.size(); j++) {
                    parejas.merge(Set.of(elegidos.get(i), elegidos.get(j)), 1, Integer::sum);
                }
            }
            candidatos.forEach(id -> restantes.merge(id, -1, Integer::sum));
            for (Long id : elegidos) {
                int nuevos = asignados.merge(id, 1, Integer::sum);
                boolean sobreCuota = nuevos - meta.get(id) > 1 + 1e-9;
                String motivo = null;
                if (sobreCuota) {
                    motivo = "Asignado sobre su cuota: solo " + candidatos.size()
                            + " persona(s) disponible(s) para cubrir " + t.personas() + " cupo(s)";
                    excepciones.add(new Excepcion(t.configTurnoId(), t.fecha(), TipoExcepcion.SOBRE_CUOTA, id, 1,
                            motivo));
                }
                asignaciones.add(new Asignacion(t.configTurnoId(), t.fecha(), id, sobreCuota, motivo));
            }
            int faltan = t.personas() - elegidos.size();
            if (faltan > 0) {
                excepciones.add(new Excepcion(t.configTurnoId(), t.fecha(), TipoExcepcion.COBERTURA_INCOMPLETA, null,
                        faltan, "Faltan " + faltan + " de " + t.personas() + " persona(s): solo "
                        + candidatos.size() + " disponible(s) ese día"));
            }
        }

        return resumir(equipo, capacidad, cuota, meta, asignados, asignaciones, excepciones, requeridos,
                totalCubrible, sumaC);
    }

    /**
     * Recalcula las cuotas cuando el coordinador cambia a una persona en la propuesta. La
     * capacidad y la cuota no cambian (dependen de la disponibilidad); cambian los turnos
     * asignados y la desviación.
     */
    public static List<Cuota> recalcular(List<Cuota> cuotas, Map<Long, Integer> asignadosPorPersona) {
        return cuotas.stream().map(c -> {
            int a = asignadosPorPersona.getOrDefault(c.empleadoId(), 0);
            return new Cuota(c.empleadoId(), c.capacidad(), c.cuotaEsperada(), a, c.deficitPrevio(),
                    redondear(a - c.cuotaEsperada() - c.deficitPrevio()));
        }).toList();
    }

    private static int vecesJuntos(Map<Set<Long>, Integer> parejas, Long id, List<Long> elegidos) {
        int veces = 0;
        for (Long otro : elegidos) {
            veces += parejas.getOrDefault(Set.of(id, otro), 0);
        }
        return veces;
    }

    private static ResultadoAsignacion resumir(List<Persona> equipo, Map<Long, Integer> capacidad,
                                               Map<Long, Double> cuota, Map<Long, Double> meta,
                                               Map<Long, Integer> asignados, List<Asignacion> asignaciones,
                                               List<Excepcion> excepciones, int requeridos, int totalCubrible,
                                               int sumaC) {
        List<Cuota> cuotas = new ArrayList<>();
        double maxima = 0;
        for (Persona p : equipo) {
            Long id = p.empleadoId();
            double d = asignados.get(id) - meta.get(id);
            maxima = Math.max(maxima, Math.abs(d));
            cuotas.add(new Cuota(id, capacidad.get(id), redondear(cuota.get(id)), asignados.get(id),
                    redondear(p.deficitPrevio()), redondear(d)));
        }
        int cuposConExcepcion = excepciones.stream().mapToInt(Excepcion::cupos).sum();
        double pct = requeridos == 0 ? 0 : 100.0 * cuposConExcepcion / requeridos;
        return new ResultadoAsignacion(List.copyOf(asignaciones), List.copyOf(cuotas), List.copyOf(excepciones),
                requeridos, totalCubrible, sumaC, redondear(maxima), redondear(pct));
    }

    static double redondear(double valor) {
        return Math.round(valor * 100.0) / 100.0;
    }

    /** Fechas distintas con turno, útil para las pruebas y la pantalla. */
    public static Set<LocalDate> fechas(List<TurnoFecha> turnos) {
        Set<LocalDate> fechas = new TreeSet<>();
        turnos.forEach(t -> fechas.add(t.fecha()));
        return fechas;
    }
}
