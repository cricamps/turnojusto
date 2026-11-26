package cl.turnojusto.asignacion.algoritmo;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Turno tipo configurado en ms-turnos (F5): se repite cada semana el mismo día y requiere
 * una dotación fija mientras esté vigente.
 *
 * @param id           CONFIG_TURNO_ID
 * @param nombre       nombre visible
 * @param diaSemana    1 = lunes ... 7 = domingo (ISO 8601)
 * @param horaInicio   HH:MM
 * @param horaFin      HH:MM
 * @param personas     dotación requerida
 * @param vigenteDesde primer día en que aplica
 * @param vigenteHasta último día en que aplica, o {@code null} si sigue vigente
 * @param activo       si está activo
 */
public record TurnoTipo(Long id, String nombre, int diaSemana, String horaInicio, String horaFin, int personas,
                        LocalDate vigenteDesde, LocalDate vigenteHasta, boolean activo) {

    /** Indica si el turno se realiza en la fecha dada (día de la semana y vigencia). */
    public boolean aplicaEn(LocalDate fecha) {
        return activo
                && fecha.getDayOfWeek() == DayOfWeek.of(diaSemana)
                && !fecha.isBefore(vigenteDesde)
                && (vigenteHasta == null || !fecha.isAfter(vigenteHasta));
    }
}
