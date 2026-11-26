package cl.turnojusto.asignacion.algoritmo;

import java.time.LocalDate;
import java.util.List;

/**
 * Integrante del equipo, tal como lo necesita el algoritmo.
 *
 * @param empleadoId     ficha en ms-empleados
 * @param ingreso        fecha de ingreso a la rotación: antes de esa fecha no se le asignan turnos (CP-06)
 * @param desactivacion  fecha desde la que ya no está activo, o {@code null} (CP-15)
 * @param restricciones  rangos en que registró que no puede (no puede, vacaciones, licencia o permiso; CP-14)
 * @param deficitPrevio  turnos que se le deben de meses anteriores (cuota − cubiertos); negativo si cubrió de más
 */
public record Persona(Long empleadoId, LocalDate ingreso, LocalDate desactivacion, List<Rango> restricciones,
                      double deficitPrevio) {

    public Persona {
        restricciones = restricciones == null ? List.of() : List.copyOf(restricciones);
    }

    /** Puede cubrir un turno en la fecha si ya ingresó a la rotación, sigue activa y no tiene restricción. */
    public boolean disponibleEn(LocalDate fecha) {
        if (ingreso != null && fecha.isBefore(ingreso)) {
            return false;
        }
        if (desactivacion != null && !fecha.isBefore(desactivacion)) {
            return false;
        }
        return restricciones.stream().noneMatch(r -> r.contiene(fecha));
    }

    /** Rango de fechas cerrado. */
    public record Rango(LocalDate desde, LocalDate hasta) {

        public boolean contiene(LocalDate fecha) {
            return !fecha.isBefore(desde) && !fecha.isAfter(hasta);
        }
    }
}
