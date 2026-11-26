package cl.turnojusto.asignacion.algoritmo;

import java.time.LocalDate;
import java.util.List;

/**
 * Resultado de una ejecución del algoritmo para un equipo y mes.
 *
 * @param asignaciones       personas propuestas para cada turno
 * @param cuotas             cálculo de equidad por persona
 * @param excepciones        desviaciones al criterio, con su causa
 * @param turnosRequeridos   suma de la dotación de todos los turnos del mes
 * @param totalTurnosPersona T: turnos-persona que se pueden cubrir (dotación limitada por las personas disponibles)
 * @param sumaCapacidad      Σc
 * @param desviacionMaxima   mayor |d| acumulada del equipo (meta ≤ 1)
 * @param pctExcepciones     cupos con excepción sobre los turnos requeridos, en porcentaje (meta ≤ 5 %)
 */
public record ResultadoAsignacion(List<Asignacion> asignaciones, List<Cuota> cuotas, List<Excepcion> excepciones,
                                  int turnosRequeridos, int totalTurnosPersona, int sumaCapacidad,
                                  double desviacionMaxima, double pctExcepciones) {

    /** Persona asignada a un turno. */
    public record Asignacion(Long configTurnoId, LocalDate fecha, Long empleadoId, boolean excepcion,
                             String motivoExcepcion) {
    }

    /**
     * Equidad de una persona: c, e = T × c / Σc, turnos asignados y desviación acumulada
     * d = asignados − (e + déficit previo).
     */
    public record Cuota(Long empleadoId, int capacidad, double cuotaEsperada, int asignados, double deficitPrevio,
                        double desviacion) {
    }

    /** Tipos de excepción al criterio de equidad. */
    public enum TipoExcepcion {
        COBERTURA_INCOMPLETA,
        SOBRE_CUOTA
    }

    /** Excepción registrada con su causa (se informa en la pantalla y en ms-reportes). */
    public record Excepcion(Long configTurnoId, LocalDate fecha, TipoExcepcion tipo, Long empleadoId, int cupos,
                            String motivo) {
    }
}
